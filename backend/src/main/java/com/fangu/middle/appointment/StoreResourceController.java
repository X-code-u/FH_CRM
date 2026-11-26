package com.fangu.middle.appointment;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import com.fangu.middle.appointment.ResourceService.BusinessHourSaveReq;
import com.fangu.middle.appointment.ResourceService.RoomReq;
import com.fangu.middle.appointment.ResourceService.ScheduleSaveReq;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** 门店预约资源：营业时间、房间/床位、员工排班 */
@RestController
@RequiredArgsConstructor
public class StoreResourceController {

    private final ResourceService resourceService;

    @SaCheckRole(value = {"HQ_ADMIN", "HQ_OPS", "HQ_FIN", "FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @GetMapping("/store/business-hours")
    public R<List<StoreBusinessHour>> businessHours(@RequestParam(required = false) Long storeId) {
        return R.ok(resourceService.businessHours(storeId));
    }

    @SaCheckRole(value = {"FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @PutMapping("/store/business-hours")
    public R<Void> saveBusinessHours(@RequestBody BusinessHourSaveReq req) {
        resourceService.saveBusinessHours(req);
        return R.ok(null);
    }

    @SaCheckRole(value = {"HQ_ADMIN", "HQ_OPS", "HQ_FIN", "FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @GetMapping("/room/list")
    public R<List<StoreRoom>> rooms(@RequestParam(required = false) Long storeId,
                                    @RequestParam(required = false) Boolean enabledOnly) {
        return R.ok(resourceService.rooms(storeId, enabledOnly));
    }

    @SaCheckRole(value = {"FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @PostMapping("/room")
    public R<Long> createRoom(@RequestBody RoomReq req) {
        return R.ok(resourceService.createRoom(req));
    }

    @SaCheckRole(value = {"FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @PutMapping("/room/{id}")
    public R<Void> updateRoom(@PathVariable Long id, @RequestBody RoomReq req) {
        resourceService.updateRoom(id, req);
        return R.ok(null);
    }

    @SaCheckRole(value = {"FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @PutMapping("/room/{id}/status")
    public R<Void> changeRoomStatus(@PathVariable Long id, @RequestBody RoomStatusReq req) {
        resourceService.changeRoomStatus(id, req.isEnabled());
        return R.ok(null);
    }

    @SaCheckRole(value = {"HQ_ADMIN", "HQ_OPS", "HQ_FIN", "FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @GetMapping("/staff-schedule")
    public R<List<StoreStaffSchedule>> schedules(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Long storeId) {
        return R.ok(resourceService.schedules(startDate, endDate, storeId));
    }

    @SaCheckRole(value = {"FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @PutMapping("/staff-schedule")
    public R<Void> saveSchedules(@RequestBody ScheduleSaveReq req) {
        resourceService.saveSchedules(req);
        return R.ok(null);
    }

    @Data
    public static class RoomStatusReq {
        private boolean enabled;
    }
}
