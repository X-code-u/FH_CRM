package com.fangu.middle.finance;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import com.fangu.middle.audit.Audit;
import com.fangu.middle.common.PageResult;
import com.fangu.middle.common.R;
import com.fangu.middle.datascope.DataScope;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 门店月度报销：门店提交，总部财务审核 */
@RestController
@RequestMapping("/finance/reimburse")
@RequiredArgsConstructor
public class ReimbursementController {

    private final ReimbursementService reimbursementService;

    /** 门店提交报销（含发票凭证） */
    @SaCheckRole(value = {"FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @PostMapping
    public R<String> create(@RequestBody ReimbursementService.CreateReq req) {
        return R.ok(reimbursementService.create(req));
    }

    /** 报销单分页：门店看本店，总部看全部（SQL 层追加范围条件） */
    @SaCheckRole(value = {"HQ_ADMIN", "HQ_OPS", "HQ_FIN", "FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @GetMapping("/page")
    public R<PageResult<ReimbursementService.ReimburseVO>> page(ReimbursementService.Query query) {
        return R.ok(reimbursementService.page(query));
    }

    /** 报销单详情（含发票凭证） */
    @SaCheckRole(value = {"HQ_ADMIN", "HQ_OPS", "HQ_FIN", "FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @GetMapping("/{id}")
    public R<ReimbursementService.DetailVO> detail(@PathVariable Long id) {
        return R.ok(reimbursementService.detail(id));
    }

    /** 总部财务审核通过 */
    @SaCheckRole(value = {"HQ_ADMIN", "HQ_FIN"}, mode = SaMode.OR)
    @Audit(type = "REIMBURSE_APPROVE")
    @PutMapping("/{id}/approve")
    public R<Void> approve(@PathVariable Long id) {
        reimbursementService.approve(id);
        return R.ok(null);
    }

    /** 总部财务驳回 */
    @SaCheckRole(value = {"HQ_ADMIN", "HQ_FIN"}, mode = SaMode.OR)
    @Audit(type = "REIMBURSE_REJECT")
    @PutMapping("/{id}/reject")
    public R<Void> reject(@PathVariable Long id, @RequestBody RejectReq req) {
        reimbursementService.reject(id, req.getReason());
        return R.ok(null);
    }

    @Data
    public static class RejectReq {
        private String reason;
    }
}
