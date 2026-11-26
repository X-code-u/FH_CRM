package com.fangu.middle.appointment;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import com.fangu.middle.appointment.AppointmentService.AppointReq;
import com.fangu.middle.appointment.AppointmentService.SlotVO;
import com.fangu.middle.appointment.AppointmentService.StatusReq;
import com.fangu.middle.common.PageResult;
import com.fangu.middle.common.R;
import com.fangu.middle.datascope.DataScope;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** 门店预约：日历、列表、创建改约、状态流转、可用时段与经营总览 */
@RestController
@RequestMapping("/appointment")
@RequiredArgsConstructor
public class AppointmentController {

    private final AppointmentService appointmentService;

    @SaCheckRole(value = {"HQ_ADMIN", "HQ_OPS", "HQ_FIN", "FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @GetMapping("/calendar")
    public R<CalendarVO> calendar(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(defaultValue = "day") String view,
            @RequestParam(required = false) Long staffId,
            @RequestParam(required = false) Long storeId) {
        return R.ok(appointmentService.calendar(date, view, staffId, storeId));
    }

    @SaCheckRole(value = {"HQ_ADMIN", "HQ_OPS", "HQ_FIN", "FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @GetMapping("/page")
    public R<PageResult<AppointmentVO>> page(AppointmentQuery query) {
        return R.ok(appointmentService.page(query.getPageNum(), query.getPageSize(),
                query.getStartDate(), query.getEndDate(), query.getStatus(),
                query.getStaffId(), query.getKeyword()));
    }

    @SaCheckRole(value = {"HQ_ADMIN", "HQ_OPS", "HQ_FIN", "FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @GetMapping("/{id}")
    public R<AppointmentVO> detail(@PathVariable Long id) {
        return R.ok(appointmentService.detail(id));
    }

    @SaCheckRole(value = {"HQ_ADMIN", "HQ_OPS", "HQ_FIN", "FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @GetMapping("/availability")
    public R<List<SlotVO>> availability(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam Long staffId,
            @RequestParam(required = false) Integer duration,
            @RequestParam(required = false) Long roomId,
            @RequestParam(required = false) Long storeId) {
        return R.ok(appointmentService.availability(date, staffId, duration, roomId, storeId));
    }

    @SaCheckRole(value = {"HQ_ADMIN", "HQ_OPS", "HQ_FIN", "FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @GetMapping("/overview")
    public R<OverviewVO> overview(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long storeId) {
        return R.ok(appointmentService.overview(date, storeId));
    }

    @SaCheckRole(value = {"FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @PostMapping
    public R<Long> create(@RequestBody AppointReq req) {
        return R.ok(appointmentService.create(req));
    }

    @SaCheckRole(value = {"FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable Long id, @RequestBody AppointReq req) {
        appointmentService.update(id, req);
        return R.ok(null);
    }

    @SaCheckRole(value = {"FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @PutMapping("/{id}/status")
    public R<Void> changeStatus(@PathVariable Long id, @RequestBody StatusReq req) {
        appointmentService.changeStatus(id, req.getAction(), req.getReason());
        return R.ok(null);
    }

    @Data
    public static class AppointmentQuery {
        private long pageNum = 1;
        private long pageSize = 10;
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate startDate;
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate endDate;
        private String status;
        private Long staffId;
        private String keyword;
    }
}
