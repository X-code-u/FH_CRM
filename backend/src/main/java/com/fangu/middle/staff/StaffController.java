package com.fangu.middle.staff;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import com.fangu.middle.common.PageResult;
import com.fangu.middle.common.R;
import com.fangu.middle.datascope.DataScope;
import com.fangu.middle.staff.StaffService.StaffReq;
import com.fangu.middle.staff.StaffService.StatusReq;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 门店人员管理：店长 / 美容师 */
@RestController
@RequestMapping("/staff")
@RequiredArgsConstructor
public class StaffController {

    private final StaffService staffService;

    @SaCheckRole(value = {"FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @GetMapping("/page")
    public R<PageResult<StaffVO>> page(StaffQuery query) {
        return R.ok(staffService.page(query.getPageNum(), query.getPageSize(),
                query.getKeyword(), query.getRoleType(), query.getStatus()));
    }

    @SaCheckRole(value = {"FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @PostMapping
    public R<Long> create(@RequestBody StaffReq req) {
        return R.ok(staffService.create(req));
    }

    @SaCheckRole(value = {"FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable Long id, @RequestBody StaffReq req) {
        staffService.update(id, req);
        return R.ok(null);
    }

    @SaCheckRole(value = {"FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @PutMapping("/{id}/status")
    public R<Void> changeStatus(@PathVariable Long id, @RequestBody StatusReq req) {
        staffService.changeStatus(id, req.isEnabled());
        return R.ok(null);
    }

    @Data
    public static class StaffQuery {
        private long pageNum = 1;
        private long pageSize = 10;
        private String keyword;
        private String roleType;
        private String status;
    }
}
