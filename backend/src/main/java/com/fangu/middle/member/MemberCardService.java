package com.fangu.middle.member;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fangu.middle.auth.AuthService;
import com.fangu.middle.common.BizException;
import com.fangu.middle.common.PageResult;
import com.fangu.middle.member.MemberQueryMapper.CardVO;
import com.fangu.middle.member.MemberQueryMapper.FlowVO;
import com.fangu.middle.org.Store;
import com.fangu.middle.org.StoreService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** 会员卡：开卡收银、次卡/储值卡耗卡核销、卡台账与流水 */
@Service
@RequiredArgsConstructor
public class MemberCardService {

    private final MemberCardMapper cardMapper;
    private final MemberCardFlowMapper flowMapper;
    private final MemberQueryMapper queryMapper;
    private final MemberService memberService;
    private final CardProductService productService;
    private final StoreService storeService;
    private final AuthService authService;

    public PageResult<CardVO> page(long pageNum, long pageSize, String cardNo, String phone, String status) {
        return PageResult.of(queryMapper.selectCardPage(
                new Page<>(pageNum, pageSize),
                blankToNull(cardNo), blankToNull(phone), blankToNull(status)));
    }

    public DetailVO detail(Long id) {
        MemberCard card = requireCard(id);
        DetailVO vo = new DetailVO();
        vo.setCard(card);
        vo.setFlows(queryMapper.selectFlows(id));
        return vo;
    }

    /** 开卡收银：卡项内容按快照写入会员卡，调价不回溯历史 */
    @Transactional
    public Long open(OpenReq req) {
        if (req.getRequestNo() == null || req.getRequestNo().isBlank()) {
            throw new BizException(40001, "缺少幂等号 requestNo");
        }
        MemberCard exists = cardMapper.selectOne(Wrappers.<MemberCard>lambdaQuery()
                .eq(MemberCard::getRequestNo, req.getRequestNo())
                .last("LIMIT 1"));
        if (exists != null) {
            return exists.getId();
        }
        if (req.getProductId() == null) {
            throw new BizException(40001, "请选择卡项");
        }
        Long storeId = memberService.resolveStoreId(req.getStoreId());
        Store store = storeService.getById(storeId);
        if (store == null) {
            throw new BizException(40001, "门店不存在或无权访问");
        }
        CardProduct product = productService.requireEnabled(req.getProductId());

        Member member;
        if (req.getMemberId() != null) {
            member = memberService.requireMember(req.getMemberId());
        } else {
            member = memberService.findByPhone(req.getPhone());
            if (member == null) {
                MemberService.MemberReq mr = new MemberService.MemberReq();
                mr.setName(req.getMemberName());
                mr.setPhone(req.getPhone());
                mr.setGender(req.getGender());
                mr.setSource(req.getSource());
                mr.setBeautician(req.getBeautician());
                member = memberService.createForStore(storeId, mr);
            }
        }

        MemberCard card = new MemberCard();
        card.setCardNo("VIPT" + System.nanoTime() % 1_000_000_000L);
        card.setMemberId(member.getId());
        card.setMemberName(member.getName());
        card.setMemberPhone(member.getPhone());
        card.setStoreId(storeId);
        card.setFranchiseeId(store.getFranchiseeId());
        card.setProductId(product.getId());
        card.setProductName(product.getProductName());
        card.setCardType(product.getCardType());
        card.setFacePrice(product.getFacePrice());
        card.setPaymentMethod(blankToNull(req.getPaymentMethod()));
        if ("TIMES".equals(product.getCardType())) {
            int total = product.getTotalTimes() == null ? 0 : product.getTotalTimes();
            int gift = product.getGiftTimes() == null ? 0 : product.getGiftTimes();
            card.setTotalTimes(total);
            card.setGiftTimes(gift);
            card.setRemainTimes(total);
            card.setRemainGiftTimes(gift);
            card.setInitAmount(BigDecimal.ZERO);
            card.setInitGiftAmount(BigDecimal.ZERO);
            card.setBalance(BigDecimal.ZERO);
        } else {
            BigDecimal base = product.getBaseAmount() == null ? BigDecimal.ZERO : product.getBaseAmount();
            BigDecimal gift = product.getGiftAmount() == null ? BigDecimal.ZERO : product.getGiftAmount();
            card.setTotalTimes(0);
            card.setGiftTimes(0);
            card.setRemainTimes(0);
            card.setRemainGiftTimes(0);
            card.setInitAmount(base);
            card.setInitGiftAmount(gift);
            card.setBalance(base.add(gift));
        }
        int validMonths = product.getValidMonths() == null ? 12 : product.getValidMonths();
        card.setStatus("ACTIVE");
        card.setExpireDate(LocalDate.now().plusMonths(validMonths));
        card.setOpenedAt(OffsetDateTime.now());
        card.setOpenedBy(authService.current().getUserId());
        card.setRequestNo(req.getRequestNo());
        card.setRemark(blankToNull(req.getRemark()));
        try {
            cardMapper.insert(card);
        } catch (DuplicateKeyException e) {
            throw new BizException(40005, "开卡请求重复，请刷新后查看");
        }
        card.setCardNo(String.format("VIP%08d", card.getId()));
        cardMapper.updateById(card);

        MemberCardFlow flow = new MemberCardFlow();
        flow.setCardId(card.getId());
        flow.setStoreId(storeId);
        flow.setFranchiseeId(store.getFranchiseeId());
        flow.setFlowType("OPEN");
        flow.setTimesChange(card.getTotalTimes());
        flow.setGiftTimesChange(card.getGiftTimes());
        flow.setAmountChange(card.getInitAmount().add(card.getInitGiftAmount()));
        flow.setBalanceAfter(card.getBalance());
        flow.setRemainTimesAfter(card.getRemainTimes());
        flow.setRemainGiftTimesAfter(card.getRemainGiftTimes());
        flow.setBeautician(blankToNull(req.getBeautician()));
        flow.setBizNo(card.getCardNo());
        flow.setRequestNo(req.getRequestNo());
        flow.setRemark("开卡");
        flow.setCreatedBy(authService.current().getUserId());
        flowMapper.insert(flow);
        return card.getId();
    }

    /** 耗卡核销：次卡优先扣赠送次数，储值卡按金额扣减余额 */
    @Transactional
    public Long consume(ConsumeReq req) {
        if (req.getRequestNo() == null || req.getRequestNo().isBlank()) {
            throw new BizException(40001, "缺少幂等号 requestNo");
        }
        MemberCardFlow exists = flowMapper.selectOne(Wrappers.<MemberCardFlow>lambdaQuery()
                .eq(MemberCardFlow::getRequestNo, req.getRequestNo())
                .last("LIMIT 1"));
        if (exists != null) {
            return exists.getId();
        }
        if (req.getCardId() == null) {
            throw new BizException(40001, "请选择会员卡");
        }
        if (req.getBeautician() == null || req.getBeautician().isBlank()) {
            throw new BizException(40001, "请选择美容师");
        }
        MemberCard card = cardMapper.selectForUpdate(req.getCardId());
        if (card == null) {
            throw new BizException(40001, "会员卡不存在或无权访问");
        }
        if (!"ACTIVE".equals(card.getStatus())) {
            throw new BizException(40004, "会员卡当前状态不可耗卡");
        }
        if (card.getExpireDate() != null && card.getExpireDate().isBefore(LocalDate.now())) {
            card.setStatus("EXPIRED");
            cardMapper.updateById(card);
            throw new BizException(40004, "会员卡已过期，请先申请延期");
        }

        int times = 0;
        int giftUsed = 0;
        int paidUsed = 0;
        BigDecimal amount = BigDecimal.ZERO;
        if ("TIMES".equals(card.getCardType())) {
            times = req.getTimes() == null ? 1 : req.getTimes();
            if (times <= 0) {
                throw new BizException(40001, "扣减次数需大于 0");
            }
            int remain = n(card.getRemainTimes());
            int remainGift = n(card.getRemainGiftTimes());
            giftUsed = Math.min(remainGift, times);
            paidUsed = times - giftUsed;
            if (paidUsed > remain) {
                throw new BizException(40004, "剩余次数不足，当前可用 " + (remain + remainGift) + " 次");
            }
            card.setRemainGiftTimes(remainGift - giftUsed);
            card.setRemainTimes(remain - paidUsed);
        } else {
            amount = req.getAmount();
            if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BizException(40001, "请填写本次消费金额");
            }
            if (req.getServiceName() == null || req.getServiceName().isBlank()) {
                throw new BizException(40001, "请填写消费的服务项目");
            }
            BigDecimal balance = card.getBalance() == null ? BigDecimal.ZERO : card.getBalance();
            if (balance.compareTo(amount) < 0) {
                throw new BizException(40004, "储值余额不足，当前余额 " + balance.toPlainString() + " 元");
            }
            card.setBalance(balance.subtract(amount));
        }
        cardMapper.updateById(card);

        MemberCardFlow flow = new MemberCardFlow();
        flow.setCardId(card.getId());
        flow.setStoreId(card.getStoreId());
        flow.setFranchiseeId(card.getFranchiseeId());
        flow.setFlowType("CONSUME");
        flow.setTimesChange(-times);
        flow.setGiftTimesChange(-giftUsed);
        flow.setAmountChange(amount.negate());
        flow.setBalanceAfter(card.getBalance() == null ? BigDecimal.ZERO : card.getBalance());
        flow.setRemainTimesAfter(n(card.getRemainTimes()));
        flow.setRemainGiftTimesAfter(n(card.getRemainGiftTimes()));
        flow.setServiceName(blankToNull(req.getServiceName()));
        flow.setBeautician(req.getBeautician().trim());
        flow.setRequestNo(req.getRequestNo());
        flow.setRemark(blankToNull(req.getRemark()));
        flow.setCreatedBy(authService.current().getUserId());
        try {
            flowMapper.insert(flow);
        } catch (DuplicateKeyException e) {
            throw new BizException(40005, "耗卡请求重复，请刷新后查看");
        }
        flow.setBizNo(String.format("HK%08d", flow.getId()));
        flowMapper.updateById(flow);
        return flow.getId();
    }

    /** 有效期延期：每卡仅一次，延长 1~3 个月；已过期卡延期后恢复生效 */
    @Transactional
    public LocalDate extend(ExtendReq req) {
        if (req.getCardId() == null) {
            throw new BizException(40001, "请选择会员卡");
        }
        int months = req.getMonths() == null ? 0 : req.getMonths();
        if (months < 1 || months > 3) {
            throw new BizException(40001, "延期时长需为 1~3 个月");
        }
        MemberCard card = cardMapper.selectForUpdate(req.getCardId());
        if (card == null) {
            throw new BizException(40001, "会员卡不存在或无权访问");
        }
        if ("CLOSED".equals(card.getStatus()) || "REFUNDING".equals(card.getStatus())) {
            throw new BizException(40004, "会员卡当前状态不可延期");
        }
        Long extended = flowMapper.selectCount(Wrappers.<MemberCardFlow>lambdaQuery()
                .eq(MemberCardFlow::getCardId, card.getId())
                .eq(MemberCardFlow::getFlowType, "EXTEND"));
        if (extended != null && extended > 0) {
            throw new BizException(40004, "每张卡仅可延期一次，该卡已延期过");
        }
        LocalDate base = card.getExpireDate() == null || card.getExpireDate().isBefore(LocalDate.now())
                ? LocalDate.now() : card.getExpireDate();
        LocalDate newExpire = base.plusMonths(months);
        card.setExpireDate(newExpire);
        if ("EXPIRED".equals(card.getStatus())) {
            card.setStatus("ACTIVE");
        }
        cardMapper.updateById(card);

        MemberCardFlow flow = new MemberCardFlow();
        flow.setCardId(card.getId());
        flow.setStoreId(card.getStoreId());
        flow.setFranchiseeId(card.getFranchiseeId());
        flow.setFlowType("EXTEND");
        flow.setTimesChange(0);
        flow.setGiftTimesChange(0);
        flow.setAmountChange(BigDecimal.ZERO);
        flow.setBalanceAfter(card.getBalance() == null ? BigDecimal.ZERO : card.getBalance());
        flow.setRemainTimesAfter(n(card.getRemainTimes()));
        flow.setRemainGiftTimesAfter(n(card.getRemainGiftTimes()));
        flow.setRemark("延期 " + months + " 个月至 " + newExpire);
        flow.setCreatedBy(authService.current().getUserId());
        flowMapper.insert(flow);
        flow.setBizNo(String.format("YQ%08d", flow.getId()));
        flowMapper.updateById(flow);
        return newExpire;
    }

    /** 门店内卡转赠：转入同门店另一会员档案，手机号不存在则顺带建档 */
    @Transactional
    public Long transfer(TransferReq req) {
        if (req.getCardId() == null) {
            throw new BizException(40001, "请选择会员卡");
        }
        if (req.getPhone() == null || !req.getPhone().trim().matches("^1[3-9]\\d{9}$")) {
            throw new BizException(40001, "请填写正确的 11 位手机号");
        }
        MemberCard card = cardMapper.selectForUpdate(req.getCardId());
        if (card == null) {
            throw new BizException(40001, "会员卡不存在或无权访问");
        }
        if (!"ACTIVE".equals(card.getStatus())) {
            throw new BizException(40004, "仅生效中的会员卡可转赠");
        }
        String phone = req.getPhone().trim();
        Member target = memberService.findByPhone(phone);
        if (target != null) {
            if (target.getId().equals(card.getMemberId())) {
                throw new BizException(40001, "不能转赠给当前持卡人");
            }
            if (!card.getStoreId().equals(target.getStoreId())) {
                throw new BizException(40001, "该会员归属其他门店，仅支持门店内转赠");
            }
        } else {
            if (req.getMemberName() == null || req.getMemberName().isBlank()) {
                throw new BizException(40001, "该手机号暂无会员档案，请填写会员姓名");
            }
            MemberService.MemberReq mr = new MemberService.MemberReq();
            mr.setName(req.getMemberName());
            mr.setPhone(phone);
            target = memberService.createForStore(card.getStoreId(), mr);
        }

        String from = card.getMemberName() + "（" + card.getMemberPhone() + "）";
        card.setMemberId(target.getId());
        card.setMemberName(target.getName());
        card.setMemberPhone(target.getPhone());
        cardMapper.updateById(card);

        MemberCardFlow flow = new MemberCardFlow();
        flow.setCardId(card.getId());
        flow.setStoreId(card.getStoreId());
        flow.setFranchiseeId(card.getFranchiseeId());
        flow.setFlowType("TRANSFER");
        flow.setTimesChange(0);
        flow.setGiftTimesChange(0);
        flow.setAmountChange(BigDecimal.ZERO);
        flow.setBalanceAfter(card.getBalance() == null ? BigDecimal.ZERO : card.getBalance());
        flow.setRemainTimesAfter(n(card.getRemainTimes()));
        flow.setRemainGiftTimesAfter(n(card.getRemainGiftTimes()));
        flow.setRemark("由 " + from + " 转赠给 " + target.getName() + "（" + target.getPhone() + "）");
        flow.setCreatedBy(authService.current().getUserId());
        flowMapper.insert(flow);
        flow.setBizNo(String.format("ZZ%08d", flow.getId()));
        flowMapper.updateById(flow);
        return target.getId();
    }

    private MemberCard requireCard(Long id) {
        MemberCard card = cardMapper.selectById(id);
        if (card == null) {
            throw new BizException(40001, "会员卡不存在或无权访问");
        }
        return card;
    }

    private int n(Integer value) {
        return value == null ? 0 : value;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    @Data
    public static class OpenReq {
        private Long storeId;
        private String requestNo;
        private Long productId;
        private Long memberId;
        private String memberName;
        private String phone;
        private String gender;
        private String source;
        private String beautician;
        /** CASH / WECHAT / ALIPAY / CARD */
        private String paymentMethod;
        private String remark;
    }

    @Data
    public static class ConsumeReq {
        private Long cardId;
        private String requestNo;
        /** 次卡扣减次数 */
        private Integer times;
        /** 储值卡消费金额 */
        private BigDecimal amount;
        private String serviceName;
        private String beautician;
        private String remark;
    }

    @Data
    public static class ExtendReq {
        private Long cardId;
        /** 延长月数 1~3 */
        private Integer months;
    }

    @Data
    public static class TransferReq {
        private Long cardId;
        private String phone;
        /** 手机号未建档时用于新建会员 */
        private String memberName;
    }

    @Data
    public static class DetailVO {
        private MemberCard card;
        private List<FlowVO> flows;
    }
}
