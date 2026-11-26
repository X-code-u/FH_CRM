package com.fangu.middle.member;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import com.fangu.middle.audit.Audit;
import com.fangu.middle.common.PageResult;
import com.fangu.middle.common.R;
import com.fangu.middle.datascope.DataScope;
import com.fangu.middle.member.MemberCardService.ConsumeReq;
import com.fangu.middle.member.MemberCardService.DetailVO;
import com.fangu.middle.member.MemberCardService.OpenReq;
import com.fangu.middle.member.MemberQueryMapper.CardVO;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/** 会员卡：开卡收银、耗卡核销与卡台账 */
@RestController
@RequestMapping("/member-card")
@RequiredArgsConstructor
public class MemberCardController {

    private final MemberCardService cardService;

    @SaCheckRole(value = {"HQ_ADMIN", "HQ_OPS", "HQ_FIN", "FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @GetMapping("/page")
    public R<PageResult<CardVO>> page(CardQuery query) {
        return R.ok(cardService.page(query.getPageNum(), query.getPageSize(),
                query.getCardNo(), query.getPhone(), query.getStatus()));
    }

    @SaCheckRole(value = {"HQ_ADMIN", "HQ_OPS", "HQ_FIN", "FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @GetMapping("/{id}")
    public R<DetailVO> detail(@PathVariable Long id) {
        return R.ok(cardService.detail(id));
    }

    @SaCheckRole(value = {"FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @Audit(type = "MEMBER_CARD_OPEN")
    @PostMapping("/open")
    public R<Long> open(@RequestBody OpenReq req) {
        return R.ok(cardService.open(req));
    }

    @SaCheckRole(value = {"FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @Audit(type = "MEMBER_CARD_CONSUME")
    @PostMapping("/consume")
    public R<Long> consume(@RequestBody ConsumeReq req) {
        return R.ok(cardService.consume(req));
    }

    @SaCheckRole(value = {"FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @Audit(type = "MEMBER_CARD_EXTEND")
    @PostMapping("/extend")
    public R<LocalDate> extend(@RequestBody MemberCardService.ExtendReq req) {
        return R.ok(cardService.extend(req));
    }

    @SaCheckRole(value = {"FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @Audit(type = "MEMBER_CARD_TRANSFER")
    @PostMapping("/transfer")
    public R<Long> transfer(@RequestBody MemberCardService.TransferReq req) {
        return R.ok(cardService.transfer(req));
    }

    @Data
    public static class CardQuery {
        private long pageNum = 1;
        private long pageSize = 10;
        private String cardNo;
        private String phone;
        private String status;
    }
}
