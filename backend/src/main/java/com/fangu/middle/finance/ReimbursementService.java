package com.fangu.middle.finance;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fangu.middle.auth.AuthService;
import com.fangu.middle.auth.CurrentAccount;
import com.fangu.middle.common.BizException;
import com.fangu.middle.common.PageResult;
import com.fangu.middle.org.Store;
import com.fangu.middle.org.StoreService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 门店月度报销：门店按月份提交报销（项目 + 金额 + 发票凭证）-> 总部财务审核（通过 / 驳回）。
 * 状态沿用单据枚举：PENDING 待审核、CONFIRMED 已通过、CANCELLED 已驳回。
 */
@Service
@RequiredArgsConstructor
public class ReimbursementService {

    private static final DateTimeFormatter NO_MONTH = DateTimeFormatter.ofPattern("yyyyMM");
    private static final int MAX_VOUCHERS = 9;

    private final StoreReimbursementMapper reimbursementMapper;
    private final StoreReimbursementVoucherMapper voucherMapper;
    private final StoreService storeService;
    private final AuthService authService;

    /** 门店提交报销 */
    @Transactional
    public String create(CreateReq req) {
        if (req.getItemName() == null || req.getItemName().isBlank()) {
            throw new BizException(40001, "请选择报销项目");
        }
        if (req.getAmount() == null || req.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(40001, "报销金额必须大于 0");
        }
        if (req.getVouchers() == null || req.getVouchers().isEmpty()) {
            throw new BizException(40001, "请至少上传 1 张发票凭证");
        }
        if (req.getVouchers().size() > MAX_VOUCHERS) {
            throw new BizException(40001, "最多上传 " + MAX_VOUCHERS + " 张发票凭证");
        }
        YearMonth month = parseMonth(req.getMonth());
        Store store = resolveStore(req.getStoreId());
        CurrentAccount acc = authService.current();

        StoreReimbursement record = new StoreReimbursement();
        record.setStoreId(store.getId());
        record.setFranchiseeId(store.getFranchiseeId());
        record.setReimburseMonth(month.toString());
        record.setItemName(req.getItemName().trim());
        record.setAmount(req.getAmount().setScale(2, RoundingMode.HALF_UP));
        record.setRemark(req.getRemark());
        record.setStatus("PENDING");
        record.setCreatedBy(acc.getUserId());
        insertWithNo(record, month);

        for (VoucherReq voucherReq : req.getVouchers()) {
            if (voucherReq.getUrl() == null || voucherReq.getUrl().isBlank()) {
                throw new BizException(40001, "发票凭证地址无效，请重新上传");
            }
            StoreReimbursementVoucher voucher = new StoreReimbursementVoucher();
            voucher.setReimbursementId(record.getId());
            voucher.setStoreId(store.getId());
            voucher.setFranchiseeId(store.getFranchiseeId());
            voucher.setFileUrl(voucherReq.getUrl());
            voucher.setFileName(voucherReq.getName());
            voucherMapper.insert(voucher);
        }
        return record.getReimbursementNo();
    }

    public PageResult<ReimburseVO> page(Query query) {
        Page<StoreReimbursement> page = reimbursementMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()),
                Wrappers.<StoreReimbursement>lambdaQuery()
                        .eq(query.getMonth() != null && !query.getMonth().isBlank(),
                                StoreReimbursement::getReimburseMonth, query.getMonth())
                        .eq(query.getStatus() != null && !query.getStatus().isBlank(),
                                StoreReimbursement::getStatus, query.getStatus())
                        .eq(query.getStoreId() != null, StoreReimbursement::getStoreId, query.getStoreId())
                        .orderByDesc(StoreReimbursement::getId));

        List<Long> ids = page.getRecords().stream().map(StoreReimbursement::getId).toList();
        Map<Long, Long> voucherCounts = ids.isEmpty() ? Map.of() : voucherMapper.selectList(
                        Wrappers.<StoreReimbursementVoucher>lambdaQuery()
                                .in(StoreReimbursementVoucher::getReimbursementId, ids))
                .stream()
                .collect(Collectors.groupingBy(StoreReimbursementVoucher::getReimbursementId,
                        Collectors.counting()));
        Map<Long, Store> stores = storeMap(page.getRecords().stream()
                .map(StoreReimbursement::getStoreId).filter(Objects::nonNull).distinct().toList());

        PageResult<ReimburseVO> result = new PageResult<>();
        result.setTotal(page.getTotal());
        result.setRecords(page.getRecords().stream().map(r -> {
            ReimburseVO vo = ReimburseVO.from(r);
            vo.setVoucherCount(voucherCounts.getOrDefault(r.getId(), 0L));
            fillStore(vo, stores.get(r.getStoreId()));
            return vo;
        }).toList());
        return result;
    }

    public DetailVO detail(Long id) {
        StoreReimbursement record = reimbursementMapper.selectById(id);
        if (record == null) {
            throw new BizException(40001, "报销单不存在或无权访问");
        }
        DetailVO vo = new DetailVO();
        vo.setRecord(ReimburseVO.from(record));
        fillStore(vo.getRecord(), storeService.getById(record.getStoreId()));
        vo.setVouchers(voucherMapper.selectList(Wrappers.<StoreReimbursementVoucher>lambdaQuery()
                .eq(StoreReimbursementVoucher::getReimbursementId, id)
                .orderByAsc(StoreReimbursementVoucher::getId)));
        vo.getRecord().setVoucherCount((long) vo.getVouchers().size());
        return vo;
    }

    /** 总部财务审核通过 */
    @Transactional
    public void approve(Long id) {
        StoreReimbursement record = reimbursementMapper.selectById(id);
        if (record == null) {
            throw new BizException(40001, "报销单不存在");
        }
        if (!"PENDING".equals(record.getStatus())) {
            throw new BizException(40004, "仅待审核报销单可审核");
        }
        if (reimbursementMapper.approveIfPending(id, authService.current().getUserId()) == 0) {
            throw new BizException(40005, "单据状态已变更，请刷新后重试");
        }
    }

    /** 总部财务驳回（必须填写原因） */
    @Transactional
    public void reject(Long id, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new BizException(40001, "请填写驳回原因");
        }
        StoreReimbursement record = reimbursementMapper.selectById(id);
        if (record == null) {
            throw new BizException(40001, "报销单不存在");
        }
        if (!"PENDING".equals(record.getStatus())) {
            throw new BizException(40004, "仅待审核报销单可驳回");
        }
        if (reimbursementMapper.rejectIfPending(id, authService.current().getUserId(), reason) == 0) {
            throw new BizException(40005, "单据状态已变更，请刷新后重试");
        }
    }

    private YearMonth parseMonth(String month) {
        if (month == null || month.isBlank()) {
            throw new BizException(40001, "请选择报销月份");
        }
        try {
            return YearMonth.parse(month.trim());
        } catch (Exception e) {
            throw new BizException(40001, "报销月份格式应为 yyyy-MM");
        }
    }

    /** 报销归属校验：门店账号只能提交本门店，加盟商只能给名下门店提交 */
    private Store resolveStore(Long storeId) {
        CurrentAccount acc = authService.current();
        Long target = storeId == null ? acc.getStoreId() : storeId;
        if (target == null) {
            throw new BizException(40001, "当前账号未绑定门店，无法提交报销");
        }
        Store store = storeService.getById(target);
        if (store == null || !Boolean.TRUE.equals(store.getIsActive())) {
            throw new BizException(40002, "门店不存在或已停用");
        }
        if ("STORE".equals(acc.getDataScope()) && !target.equals(acc.getStoreId())) {
            throw new BizException(403, "只能提交本门店的报销");
        }
        if ("FRANCHISEE".equals(acc.getDataScope())
                && !Objects.equals(store.getFranchiseeId(), acc.getFranchiseeId())) {
            throw new BizException(403, "只能提交名下门店的报销");
        }
        if ("ALL".equals(acc.getDataScope())) {
            throw new BizException(403, "报销由门店发起，总部不支持提交");
        }
        return store;
    }

    /** 单号 BX + yyyyMM + 4 位当月流水，唯一冲突重试一次 */
    private void insertWithNo(StoreReimbursement record, YearMonth month) {
        String monthPart = month.format(NO_MONTH);
        for (int attempt = 0; attempt < 2; attempt++) {
            record.setReimbursementNo("BX" + monthPart
                    + String.format("%04d", reimbursementMapper.maxSeq(monthPart) + 1));
            try {
                reimbursementMapper.insert(record);
                return;
            } catch (DuplicateKeyException e) {
                if (attempt == 1) {
                    throw new BizException(40005, "单号生成并发冲突，请重试");
                }
            }
        }
    }

    private Map<Long, Store> storeMap(List<Long> ids) {
        Map<Long, Store> map = new LinkedHashMap<>();
        for (Long id : ids) {
            Store store = storeService.getById(id);
            if (store != null) {
                map.put(id, store);
            }
        }
        return map;
    }

    private void fillStore(ReimburseVO vo, Store store) {
        if (store != null) {
            vo.setStoreCode(store.getStoreCode());
            vo.setStoreName(store.getName());
        }
    }

    @Data
    public static class CreateReq {
        private Long storeId;
        /** 报销月份 yyyy-MM */
        private String month;
        private String itemName;
        private BigDecimal amount;
        private String remark;
        private List<VoucherReq> vouchers;
    }

    @Data
    public static class VoucherReq {
        private String url;
        private String name;
    }

    @Data
    public static class Query {
        private long pageNum = 1;
        private long pageSize = 10;
        private String month;
        private String status;
        private Long storeId;
    }

    @Data
    public static class ReimburseVO {
        private Long id;
        private String reimbursementNo;
        private Long storeId;
        private String storeCode;
        private String storeName;
        private String reimburseMonth;
        private String itemName;
        private BigDecimal amount;
        private String remark;
        private String status;
        private String rejectReason;
        private Long voucherCount;
        private OffsetDateTime reviewedAt;
        private OffsetDateTime createdAt;

        static ReimburseVO from(StoreReimbursement r) {
            ReimburseVO vo = new ReimburseVO();
            vo.id = r.getId();
            vo.reimbursementNo = r.getReimbursementNo();
            vo.storeId = r.getStoreId();
            vo.reimburseMonth = r.getReimburseMonth();
            vo.itemName = r.getItemName();
            vo.amount = r.getAmount();
            vo.remark = r.getRemark();
            vo.status = r.getStatus();
            vo.rejectReason = r.getRejectReason();
            vo.reviewedAt = r.getReviewedAt();
            vo.createdAt = r.getCreatedAt();
            return vo;
        }
    }

    @Data
    public static class DetailVO {
        private ReimburseVO record;
        private List<StoreReimbursementVoucher> vouchers;
    }
}
