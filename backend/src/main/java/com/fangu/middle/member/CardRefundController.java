package com.fangu.middle.member;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import com.fangu.middle.audit.Audit;
import com.fangu.middle.common.PageResult;
import com.fangu.middle.common.R;
import com.fangu.middle.datascope.DataScope;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 退卡：门店提交申请，总部审批通过/驳回 */
@RestController
@RequestMapping("/member-card/refund")
@RequiredArgsConstructor
public class CardRefundController {

    private final CardRefundService refundService;

    @SaCheckRole(value = {"FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @Audit(type = "MEMBER_CARD_REFUND_APPLY")
    @PostMapping
    public R<String> apply(@RequestBody CardRefundService.ApplyReq req) {
        return R.ok(refundService.apply(req));
    }

    @SaCheckRole(value = {"HQ_ADMIN", "HQ_OPS", "HQ_FIN", "FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @GetMapping("/page")
    public R<PageResult<CardRefundService.RefundVO>> page(CardRefundService.Query query) {
        return R.ok(refundService.page(query));
    }

    @SaCheckRole(value = {"HQ_ADMIN", "HQ_FIN"}, mode = SaMode.OR)
    @Audit(type = "MEMBER_CARD_REFUND_APPROVE")
    @PutMapping("/{id}/approve")
    public R<Void> approve(@PathVariable Long id) {
        refundService.approve(id);
        return R.ok(null);
    }

    @SaCheckRole(value = {"HQ_ADMIN", "HQ_FIN"}, mode = SaMode.OR)
    @Audit(type = "MEMBER_CARD_REFUND_REJECT")
    @PutMapping("/{id}/reject")
    public R<Void> reject(@PathVariable Long id, @RequestBody RejectReq req) {
        refundService.reject(id, req.getReason());
        return R.ok(null);
    }

    @Data
    public static class RejectReq {
        private String reason;
    }
}
