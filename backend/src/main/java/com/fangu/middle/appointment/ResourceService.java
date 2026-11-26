package com.fangu.middle.appointment;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fangu.middle.auth.AuthService;
import com.fangu.middle.auth.CurrentAccount;
import com.fangu.middle.common.BizException;
import com.fangu.middle.org.Store;
import com.fangu.middle.org.StoreService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 门店预约资源：营业时间、房间/床位、员工排班 */
@Service
@RequiredArgsConstructor
public class ResourceService {

    private static final LocalTime DEFAULT_OPEN = LocalTime.of(9, 0);
    private static final LocalTime DEFAULT_CLOSE = LocalTime.of(21, 0);

    private final StoreBusinessHourMapper businessHourMapper;
    private final StoreRoomMapper roomMapper;
    private final StoreStaffScheduleMapper scheduleMapper;
    private final AppointmentQueryMapper queryMapper;
    private final StoreService storeService;
    private final AuthService authService;

    /** 门店账号取自身门店；加盟商校验归属；总部（ALL）按传入门店只读 */
    public Long resolveStoreId(Long storeId) {
        CurrentAccount acc = authService.current();
        if (acc.getStoreId() != null) {
            return acc.getStoreId();
        }
        if (storeId == null) {
            throw new BizException(40001, "请选择门店");
        }
        Store store = storeService.getById(storeId);
        if (store == null) {
            throw new BizException(40001, "门店不存在或无权访问");
        }
        if ("ALL".equals(acc.getDataScope())) {
            return storeId;
        }
        if (acc.getFranchiseeId() == null || !acc.getFranchiseeId().equals(store.getFranchiseeId())) {
            throw new BizException(40001, "门店不存在或无权访问");
        }
        return storeId;
    }

    // ---------- 营业时间 ----------

    public List<StoreBusinessHour> businessHours(Long storeId) {
        Long sid = resolveStoreId(storeId);
        List<StoreBusinessHour> rows = businessHourMapper.selectList(
                Wrappers.<StoreBusinessHour>lambdaQuery()
                        .eq(StoreBusinessHour::getStoreId, sid)
                        .orderByAsc(StoreBusinessHour::getWeekday));
        List<StoreBusinessHour> result = new ArrayList<>();
        for (int weekday = 1; weekday <= 7; weekday++) {
            final int wd = weekday;
            StoreBusinessHour row = rows.stream()
                    .filter(r -> r.getWeekday() != null && r.getWeekday() == wd)
                    .findFirst().orElse(null);
            if (row == null) {
                row = new StoreBusinessHour();
                row.setStoreId(sid);
                row.setWeekday(weekday);
                row.setOpenTime(DEFAULT_OPEN);
                row.setCloseTime(DEFAULT_CLOSE);
                row.setClosed(false);
            }
            result.add(row);
        }
        return result;
    }

    @Transactional
    public void saveBusinessHours(BusinessHourSaveReq req) {
        Long sid = resolveStoreId(req.getStoreId());
        Store store = storeService.getById(sid);
        if (req.getHours() == null || req.getHours().isEmpty()) {
            throw new BizException(40001, "请填写营业时间");
        }
        Set<Integer> weekdays = new HashSet<>();
        for (HourItem item : req.getHours()) {
            if (item.getWeekday() == null || item.getWeekday() < 1 || item.getWeekday() > 7) {
                throw new BizException(40001, "星期取值需为 1-7");
            }
            if (!weekdays.add(item.getWeekday())) {
                throw new BizException(40001, "同一星期不能重复配置");
            }
            if (!Boolean.TRUE.equals(item.getClosed())) {
                LocalTime open = item.getOpenTime() == null ? DEFAULT_OPEN : item.getOpenTime();
                LocalTime close = item.getCloseTime() == null ? DEFAULT_CLOSE : item.getCloseTime();
                if (!close.isAfter(open)) {
                    throw new BizException(40001, "闭店时间需晚于营业时间");
                }
                item.setOpenTime(open);
                item.setCloseTime(close);
            }
        }
        businessHourMapper.delete(Wrappers.<StoreBusinessHour>lambdaQuery()
                .eq(StoreBusinessHour::getStoreId, sid));
        for (HourItem item : req.getHours()) {
            StoreBusinessHour row = new StoreBusinessHour();
            row.setStoreId(sid);
            row.setFranchiseeId(store == null ? null : store.getFranchiseeId());
            row.setWeekday(item.getWeekday());
            row.setOpenTime(item.getOpenTime() == null ? DEFAULT_OPEN : item.getOpenTime());
            row.setCloseTime(item.getCloseTime() == null ? DEFAULT_CLOSE : item.getCloseTime());
            row.setClosed(Boolean.TRUE.equals(item.getClosed()));
            businessHourMapper.insert(row);
        }
    }

    // ---------- 房间/床位 ----------

    public List<StoreRoom> rooms(Long storeId, Boolean enabledOnly) {
        Long sid = resolveStoreId(storeId);
        return roomMapper.selectList(Wrappers.<StoreRoom>lambdaQuery()
                .eq(StoreRoom::getStoreId, sid)
                .eq(Boolean.TRUE.equals(enabledOnly), StoreRoom::getStatus, "ENABLED")
                .orderByAsc(StoreRoom::getSortNo)
                .orderByAsc(StoreRoom::getId));
    }

    @Transactional
    public Long createRoom(RoomReq req) {
        Long sid = resolveStoreId(req.getStoreId());
        Store store = storeService.getById(sid);
        validateRoom(req);
        ensureRoomNameUnique(sid, req.getRoomName().trim(), null);
        StoreRoom room = new StoreRoom();
        room.setStoreId(sid);
        room.setFranchiseeId(store == null ? null : store.getFranchiseeId());
        room.setRoomName(req.getRoomName().trim());
        room.setRoomType("BED".equals(req.getRoomType()) ? "BED" : "ROOM");
        room.setStatus("ENABLED");
        room.setSortNo(req.getSortNo() == null ? 0 : req.getSortNo());
        roomMapper.insert(room);
        return room.getId();
    }

    @Transactional
    public void updateRoom(Long id, RoomReq req) {
        StoreRoom room = requireRoom(id);
        validateRoom(req);
        ensureRoomNameUnique(room.getStoreId(), req.getRoomName().trim(), id);
        room.setRoomName(req.getRoomName().trim());
        room.setRoomType("BED".equals(req.getRoomType()) ? "BED" : "ROOM");
        room.setSortNo(req.getSortNo() == null ? 0 : req.getSortNo());
        room.setUpdatedAt(null);
        roomMapper.updateById(room);
    }

    public void changeRoomStatus(Long id, boolean enabled) {
        StoreRoom room = requireRoom(id);
        room.setStatus(enabled ? "ENABLED" : "DISABLED");
        room.setUpdatedAt(null);
        roomMapper.updateById(room);
    }

    private StoreRoom requireRoom(Long id) {
        StoreRoom room = roomMapper.selectById(id);
        if (room == null) {
            throw new BizException(40001, "房间不存在或无权访问");
        }
        return room;
    }

    private void validateRoom(RoomReq req) {
        if (req.getRoomName() == null || req.getRoomName().isBlank()) {
            throw new BizException(40001, "请填写房间/床位名称");
        }
        if (req.getRoomName().trim().length() > 32) {
            throw new BizException(40001, "房间/床位名称不超过 32 字");
        }
    }

    private void ensureRoomNameUnique(Long storeId, String name, Long excludeId) {
        StoreRoom exists = roomMapper.selectOne(Wrappers.<StoreRoom>lambdaQuery()
                .eq(StoreRoom::getStoreId, storeId)
                .eq(StoreRoom::getRoomName, name)
                .last("LIMIT 1"));
        if (exists != null && !exists.getId().equals(excludeId)) {
            throw new BizException(40001, "该门店已存在同名房间/床位");
        }
    }

    // ---------- 员工排班 ----------

    public List<StoreStaffSchedule> schedules(LocalDate startDate, LocalDate endDate, Long storeId) {
        if (startDate == null || endDate == null) {
            throw new BizException(40001, "请选择排班日期范围");
        }
        if (endDate.isBefore(startDate)) {
            throw new BizException(40001, "结束日期不能早于开始日期");
        }
        Long sid = resolveStoreId(storeId);
        return scheduleMapper.selectList(Wrappers.<StoreStaffSchedule>lambdaQuery()
                .eq(StoreStaffSchedule::getStoreId, sid)
                .between(StoreStaffSchedule::getWorkDate, startDate, endDate)
                .orderByAsc(StoreStaffSchedule::getWorkDate)
                .orderByAsc(StoreStaffSchedule::getStaffId)
                .orderByAsc(StoreStaffSchedule::getStartTime));
    }

    @Transactional
    public void saveSchedules(ScheduleSaveReq req) {
        Long sid = resolveStoreId(req.getStoreId());
        Store store = storeService.getById(sid);
        if (req.getItems() == null) {
            return;
        }
        List<StoreStaffSchedule> records = new ArrayList<>();
        Set<String> cleared = new HashSet<>();
        for (ScheduleItem item : req.getItems()) {
            if (item.getStaffId() == null || item.getWorkDate() == null) {
                throw new BizException(40001, "排班需指定员工与日期");
            }
            StaffOptionVO staff = queryMapper.selectStaffRow(item.getStaffId());
            if (staff == null || !sid.equals(staff.getStoreId())) {
                throw new BizException(40001, "员工不存在或不属于当前门店");
            }
            String status = "REST".equals(item.getStatus()) ? "REST" : "WORK";
            LocalTime start = item.getStartTime() == null ? DEFAULT_OPEN : item.getStartTime();
            LocalTime end = item.getEndTime() == null ? DEFAULT_CLOSE : item.getEndTime();
            if (!end.isAfter(start)) {
                throw new BizException(40001, "班次结束时间需晚于开始时间");
            }
            String key = item.getStaffId() + "#" + item.getWorkDate();
            if (cleared.add(key)) {
                scheduleMapper.delete(Wrappers.<StoreStaffSchedule>lambdaQuery()
                        .eq(StoreStaffSchedule::getStoreId, sid)
                        .eq(StoreStaffSchedule::getStaffId, item.getStaffId())
                        .eq(StoreStaffSchedule::getWorkDate, item.getWorkDate()));
            }
            StoreStaffSchedule row = new StoreStaffSchedule();
            row.setStoreId(sid);
            row.setFranchiseeId(store == null ? null : store.getFranchiseeId());
            row.setStaffId(item.getStaffId());
            row.setWorkDate(item.getWorkDate());
            row.setStartTime(start);
            row.setEndTime(end);
            row.setStatus(status);
            records.add(row);
        }
        for (StoreStaffSchedule row : records) {
            scheduleMapper.insert(row);
        }
    }

    /** 某员工某天的上班班次；空表示未排班（按营业时间兜底） */
    public List<StoreStaffSchedule> shiftsOf(Long staffId, LocalDate date) {
        List<StoreStaffSchedule> rows = scheduleMapper.selectList(Wrappers.<StoreStaffSchedule>lambdaQuery()
                .eq(StoreStaffSchedule::getStaffId, staffId)
                .eq(StoreStaffSchedule::getWorkDate, date)
                .eq(StoreStaffSchedule::getStatus, "WORK")
                .orderByAsc(StoreStaffSchedule::getStartTime));
        rows.sort(Comparator.comparing(StoreStaffSchedule::getStartTime));
        return rows;
    }

    // ---------- 请求体 ----------

    @Data
    public static class BusinessHourSaveReq {
        private Long storeId;
        private List<HourItem> hours;
    }

    @Data
    public static class HourItem {
        private Integer weekday;
        private LocalTime openTime;
        private LocalTime closeTime;
        private Boolean closed;
    }

    @Data
    public static class RoomReq {
        private Long storeId;
        private String roomName;
        /** ROOM 房间 / BED 床位 */
        private String roomType;
        private Integer sortNo;
    }

    @Data
    public static class ScheduleSaveReq {
        private Long storeId;
        private List<ScheduleItem> items;
    }

    @Data
    public static class ScheduleItem {
        private Long staffId;
        private LocalDate workDate;
        private LocalTime startTime;
        private LocalTime endTime;
        /** WORK 上班 / REST 休息 */
        private String status;
    }
}
