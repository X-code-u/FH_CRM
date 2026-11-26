package com.fangu.middle.member;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fangu.middle.auth.AuthService;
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
import java.util.List;

/**
 * 退卡：门店提交申请后卡冻结为 REFUNDING，总部审批通过后卡 CLOSED 并清零权益；
 * 驳回则恢复申请前状态。次卡退款 = 售价 ÷ 购买次数 × 未用付费次数，赠送次数不退款；
 * 储值卡退本金 = max(0, 余额 - 赠送金额)。
 */
@Service
@RequiredArgsConstructor
public class CardRefundService {

    private final CardRefundMapper refundMapper;
    private final MemberCardMapper cardMapper;
    private final MemberCardFlowMapper flowMapper;
    private final StoreService storeService;
    private final AuthService authService;

    /** 门店提交退卡申请 */
    @Transactional
    public String apply(ApplyReq req) {
        if (req.getRequestNo() == null || req.getRequestNo().isBlank()) {
            throw new BizException(40001, "缺少幂等号 requestNo");
        }
        CardRefund exists = refundMapper.selectOne(Wrappers.<CardRefund>lambdaQuery()
                .eq(CardRefund::getRequestNo, req.getRequestNo())
                .last("LIMIT 1"));
        if (exists != null) {
            return exists.getRefundNo();
        }
        if (req.getCardId() == null) {
            throw new BizException(40001, "请选择会员卡");
        }
        MemberCard card = cardMapper.selectForUpdate(req.getCardId());
        if (card == null) {
            throw new BizException(40001, "会员卡不存在或无权访问");
        }
        if ("REFUNDING".equals(card.getStatus())) {
            throw new BizException(40004, "该卡已有待审批的退卡申请");
        }
        if (!"ACTIVE".equals(card.getStatus()) && !"EXPIRED".equals(card.getStatus())) {
            throw new BizException(40004, "会员卡当前状态不可退卡");
        }

        BigDecimal refundAmount;
        BigDecimal unitPrice = BigDecimal.ZERO;
        int remainTimes = 0;
        int remainGiftTimes = 0;
        if ("TIMES".equals(card.getCardType())) {
            remainTimes = n(card.getRemainTimes());
            remainGiftTimes = n(card.getRemainGiftTimes());
            int totalTimes = n(card.getTotalTimes());
            if (totalTimes <= 0) {
                throw new BizException(40001, "次卡购买次数异常，请联系总部核对卡项");
            }
            BigDecimal facePrice = card.getFacePrice() == null ? BigDecimal.ZERO : card.getFacePrice();
            unitPrice = facePrice.divide(BigDecimal.valueOf(totalTimes), 2, RoundingMode.HALF_UP);
            refundAmount = facePrice.multiply(BigDecimal.valueOf(remainTimes))
                    .divide(BigDecimal.valueOf(totalTimes), 2, RoundingMode.HALF_UP);
        } else {
            BigDecimal balance = card.getBalance() == null ? BigDecimal.ZERO : card.getBalance();
            BigDecimal gift = card.getInitGiftAmount() == null ? BigDecimal.ZERO : card.getInitGiftAmount();
            refundAmount = balance.subtract(gift).max(BigDecimal.ZERO)
                    .setScale(2, RoundingMode.HALF_UP);
        }
        if (refundAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException(40001, "当前卡无可退权益（赠送部分不退），无法申请退卡");
        }

        CardRefund refund = new CardRefund();
        refund.setRefundNo("TMP" + System.nanoTime());
        refund.setCardId(card.getId());
        refund.setCardNo(card.getCardNo());
        refund.setMemberId(card.getMemberId());
        refund.setMemberName(card.getMemberName());
        refund.setMemberPhone(card.getMemberPhone());
        refund.setStoreId(card.getStoreId());
        refund.setFranchiseeId(card.getFranchiseeId());
        refund.setCardType(card.getCardType());
        refund.setProductName(card.getProductName());
        refund.setFacePrice(card.getFacePrice() == null ? BigDecimal.ZERO : card.getFacePrice());
        refund.setRemainTimes(remainTimes);
        refund.setRemainGiftTimes(remainGiftTimes);
        refund.setUnitPrice(unitPrice);
        refund.setBalance(card.getBalance() == null ? BigDecimal.ZERO : card.getBalance());
        refund.setInitGiftAmount(card.getInitGiftAmount() == null ? BigDecimal.ZERO : card.getInitGiftAmount());
        refund.setRefundAmount(refundAmount);
        refund.setPrevStatus(card.getStatus());
        refund.setReason(blankToNull(req.getReason()));
        refund.setStatus("PENDING");
        refund.setRequestNo(req.getRequestNo());
        refund.setCreatedBy(authService.current().getUserId());
        try {
            refundMapper.insert(refund);
        } catch (DuplicateKeyException e) {
            throw new BizException(40005, "退卡申请重复，请刷新后查看");
        }
        refund.setRefundNo(String.format("TK%08d", refund.getId()));
        refundMapper.updateById(refund);

        card.setStatus("REFUNDING");
        cardMapper.updateById(card);
        return refund.getRefundNo();
    }

    /** 退卡单分页：门店看本店，总部看全部（SQL 层追加范围条件） */
    public PageResult<RefundVO> page(Query query) {
        Page<CardRefund> page = refundMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()),
                Wrappers.<CardRefund>lambdaQuery()
                        .eq(query.getStatus() != null && !query.getStatus().isBlank(),
                                CardRefund::getStatus, query.getStatus())
                        .like(query.getCardNo() != null && !query.getCardNo().isBlank(),
                                CardRefund::getCardNo, query.getCardNo())
                        .like(query.getPhone() != null && !query.getPhone().isBlank(),
                                CardRefund::getMemberPhone, query.getPhone())
                        .orderByDesc(CardRefund::getId));

        List<RefundVO> records = page.getRecords().stream().map(r -> {
            RefundVO vo = RefundVO.from(r);
            Store store = storeService.getById(r.getStoreId());
            if (store != null) {
                vo.setStoreName(store.getName());
            }
            return vo;
        }).toList();

        PageResult<RefundVO> result = new PageResult<>();
        result.setTotal(page.getTotal());
        result.setRecords(records);
        return result;
    }

    /** 总部审批通过：关卡、清零权益、写退款流水 */
    @Transactional
    public void approve(Long id) {
        CardRefund refund = requireRefund(id);
        if (!"PENDING".equals(refund.getStatus())) {
            throw new BizException(40004, "仅待审批退卡单可审批");
        }
        Long userId = authService.current().getUserId();
        if (refundMapper.approveIfPending(id, userId) == 0) {
            throw new BizException(40005, "单据状态已变更，请刷新后重试");
        }
        MemberCard card = cardMapper.selectForUpdate(refund.getCardId());
        if (card == null) {
            throw new BizException(40001, "会员卡不存在");
        }

        MemberCardFlow flow = new MemberCardFlow();
        flow.setCardId(card.getId());
        flow.setStoreId(card.getStoreId());
        flow.setFranchiseeId(card.getFranchiseeId());
        flow.setFlowType("REFUND");
        flow.setTimesChange(-n(card.getRemainTimes()));
        flow.setGiftTimesChange(-n(card.getRemainGiftTimes()));
        flow.setAmountChange(refund.getRefundAmount().negate());
        flow.setBalanceAfter(BigDecimal.ZERO);
        flow.setRemainTimesAfter(0);
        flow.setRemainGiftTimesAfter(0);
        flow.setBizNo(refund.getRefundNo());
        flow.setRequestNo(refund.getRequestNo());
        flow.setRemark("退卡退款");
        flow.setCreatedBy(userId);
        flowMapper.insert(flow);

        card.setStatus("CLOSED");
        card.setBalance(BigDecimal.ZERO);
        card.setRemainTimes(0);
        card.setRemainGiftTimes(0);
        cardMapper.updateById(card);
    }

    /** 总部驳回：恢复申请前的卡状态 */
    @Transactional
    public void reject(Long id, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new BizException(40001, "请填写驳回原因");
        }
        CardRefund refund = requireRefund(id);
        if (!"PENDING".equals(refund.getStatus())) {
            throw new BizException(40004, "仅待审批退卡单可驳回");
        }
        if (refundMapper.rejectIfPending(id, authService.current().getUserId(), reason.trim()) == 0) {
            throw new BizException(40005, "单据状态已变更，请刷新后重试");
        }
        MemberCard card = cardMapper.selectForUpdate(refund.getCardId());
        if (card != null && "REFUNDING".equals(card.getStatus())) {
            card.setStatus("EXPIRED".equals(refund.getPrevStatus()) ? "EXPIRED" : "ACTIVE");
            cardMapper.updateById(card);
        }
    }

    private CardRefund requireRefund(Long id) {
        CardRefund refund = refundMapper.selectById(id);
        if (refund == null) {
            throw new BizException(40001, "退卡单不存在");
        }
        return refund;
    }

    private int n(Integer value) {
        return value == null ? 0 : value;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    @Data
    public static class ApplyReq {
        private Long cardId;
        private String requestNo;
        private String reason;
    }

    @Data
    public static class Query {
        private long pageNum = 1;
        private long pageSize = 10;
        private String status;
        private String cardNo;
        private String phone;
    }

    @Data
    public static class RefundVO {
        private Long id;
        private String refundNo;
        private Long cardId;
        private String cardNo;
        private String memberName;
        private String memberPhone;
        private Long storeId;
        private String storeName;
        private String cardType;
        private String productName;
        private BigDecimal facePrice;
        private Integer remainTimes;
        private Integer remainGiftTimes;
        private BigDecimal unitPrice;
        private BigDecimal balance;
        private BigDecimal initGiftAmount;
        private BigDecimal refundAmount;
        private String reason;
        private String status;
        private String rejectReason;
        private OffsetDateTime reviewedAt;
        private OffsetDateTime createdAt;

        static RefundVO from(CardRefund r) {
            RefundVO vo = new RefundVO();
            vo.id = r.getId();
            vo.refundNo = r.getRefundNo();
            vo.cardId = r.getCardId();
            vo.cardNo = r.getCardNo();
            vo.memberName = r.getMemberName();
            vo.memberPhone = r.getMemberPhone();
            vo.storeId = r.getStoreId();
            vo.cardType = r.getCardType();
            vo.productName = r.getProductName();
            vo.facePrice = r.getFacePrice();
            vo.remainTimes = r.getRemainTimes();
            vo.remainGiftTimes = r.getRemainGiftTimes();
            vo.unitPrice = r.getUnitPrice();
            vo.balance = r.getBalance();
            vo.initGiftAmount = r.getInitGiftAmount();
            vo.refundAmount = r.getRefundAmount();
            vo.reason = r.getReason();
            vo.status = r.getStatus();
            vo.rejectReason = r.getRejectReason();
            vo.reviewedAt = r.getReviewedAt();
            vo.createdAt = r.getCreatedAt();
            return vo;
        }
    }
}
