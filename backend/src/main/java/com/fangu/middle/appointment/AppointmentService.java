package com.fangu.middle.appointment;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fangu.middle.audit.Audit;
import com.fangu.middle.audit.AuditContext;
import com.fangu.middle.auth.AuthService;
import com.fangu.middle.common.BizException;
import com.fangu.middle.common.PageResult;
import com.fangu.middle.org.Store;
import com.fangu.middle.org.StoreService;
import com.fangu.middle.pkg.PackageService;
import com.fangu.middle.pkg.StorePackage;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** 预约单：冲突校验、并发锁、状态机与经营总览 */
@Service
@RequiredArgsConstructor
public class AppointmentService {

    private static final DateTimeFormatter DATE_PART = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final int SLOT_MINUTES = 15;

    private final AppointmentMapper appointmentMapper;
    private final AppointmentQueryMapper queryMapper;
    private final ResourceService resourceService;
    private final PackageService packageService;
    private final StoreService storeService;
    private final AuthService authService;

    // ---------- 查询 ----------

    public CalendarVO calendar(LocalDate date, String view, Long staffId, Long storeId) {
        LocalDate day = date == null ? LocalDate.now() : date;
        boolean week = "week".equalsIgnoreCase(view);
        LocalDate start = week ? day.with(java.time.DayOfWeek.MONDAY) : day;
        LocalDate end = week ? start.plusDays(6) : day;
        Long sid = resourceService.resolveStoreId(storeId);

        CalendarVO vo = new CalendarVO();
        vo.setStoreId(sid);
        Store store = storeService.getById(sid);
        vo.setStoreName(store == null ? null : store.getName());
        vo.setView(week ? "week" : "day");
        vo.setStartDate(start.toString());
        vo.setEndDate(end.toString());
        vo.setHours(resourceService.businessHours(sid));
        vo.setStaff(queryMapper.selectStaff(sid));
        vo.setSchedules(resourceService.schedules(start, end, sid));
        vo.setRooms(resourceService.rooms(sid, true));
        List<AppointmentVO> appointments = queryMapper.selectCalendar(sid, start, end);
        if (staffId != null) {
            appointments = appointments.stream()
                    .filter(a -> staffId.equals(a.getStaffId())).toList();
        }
        vo.setAppointments(appointments);
        return vo;
    }

    public PageResult<AppointmentVO> page(Long pageNum, Long pageSize, LocalDate startDate,
                                          LocalDate endDate, String status, Long staffId, String keyword) {
        IPage<AppointmentVO> page = queryMapper.selectPage(
                new Page<>(pageNum == null ? 1 : pageNum, pageSize == null ? 10 : pageSize),
                startDate, endDate,
                status == null || status.isBlank() ? null : status,
                staffId,
                keyword == null || keyword.isBlank() ? null : keyword.trim());
        return PageResult.of(page);
    }

    public AppointmentVO detail(Long id) {
        Appointment appointment = requireAppointment(id);
        AppointmentVO vo = new AppointmentVO();
        BeanUtils.copyProperties(appointment, vo);
        Store store = storeService.getById(appointment.getStoreId());
        vo.setStoreName(store == null ? null : store.getName());
        if (appointment.getWriteoffId() != null) {
            vo.setWriteoffNo(queryMapper.selectWriteoffNo(appointment.getWriteoffId()));
        }
        return vo;
    }

    public OverviewVO overview(LocalDate date, Long storeId) {
        LocalDate day = date == null ? LocalDate.now() : date;
        Long sid = storeId == null ? null : resourceService.resolveStoreId(storeId);
        OverviewVO row = queryMapper.selectOverview(day, sid);
        OverviewVO vo = row == null ? new OverviewVO() : row;
        vo.setDate(day.toString());
        vo.setArrivedRate(rate(vo.getArrived(), vo.getTotal()));
        vo.setNoShowRate(rate(vo.getNoShow(), vo.getTotal()));
        return vo;
    }

    private BigDecimal rate(int part, int total) {
        if (total <= 0) {
            return BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(part)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
    }

    // ---------- 创建 / 改约 ----------

    @Transactional
    public Long create(AppointReq req) {
        validateBase(req);
        Appointment exists = appointmentMapper.selectOne(Wrappers.<Appointment>lambdaQuery()
                .eq(Appointment::getRequestNo, req.getRequestNo()));
        if (exists != null) {
            return exists.getId();
        }
        Long sid = resourceService.resolveStoreId(req.getStoreId());
        Store store = storeService.getById(sid);
        if (store == null) {
            throw new BizException(40001, "门店不存在或无权访问");
        }

        StorePackage pkg = packageService.requireEnabled(req.getPackageId()).getPackageInfo();
        if (!sid.equals(pkg.getStoreId())) {
            throw new BizException(40001, "套餐不属于当前门店");
        }
        StaffOptionVO staff = requireStaff(req.getStaffId(), sid);
        StoreRoom room = req.getRoomId() == null ? null : requireRoom(req.getRoomId(), sid);
        int duration = normalizeDuration(req.getDurationMinutes(), pkg.getDurationMinutes());
        LocalTime end = req.getStartTime().plusMinutes(duration);
        checkWindow(sid, req.getAppointDate(), req.getStartTime(), end, req.getStaffId());

        // 并发控制：锁美容师（与房间）行后再做重叠校验，串行化同一资源
        queryMapper.lockStaff(req.getStaffId());
        if (room != null) {
            queryMapper.lockRoom(room.getId());
        }
        checkConflict(req.getStaffId(), room == null ? null : room.getId(),
                req.getAppointDate(), req.getStartTime(), end, null);

        Appointment appointment = new Appointment();
        apply(appointment, req, sid, store, pkg, staff, room, duration, end);
        appointment.setStatus("BOOKED");
        appointment.setSource(normalizeSource(req.getSource()));
        appointment.setCreatedBy(authService.current().getUserId());
        insertWithNo(appointment, req.getRequestNo());
        return appointment.getId();
    }

    @Transactional
    public void update(Long id, AppointReq req) {
        Appointment old = requireAppointment(id);
        if (!"BOOKED".equals(old.getStatus())) {
            throw new BizException(40004, "仅已预约的预约单可改期或换人");
        }
        validateBase(req);
        Long sid = old.getStoreId();
        Store store = storeService.getById(sid);
        StorePackage pkg = packageService.requireEnabled(req.getPackageId()).getPackageInfo();
        if (!sid.equals(pkg.getStoreId())) {
            throw new BizException(40001, "套餐不属于当前门店");
        }
        StaffOptionVO staff = requireStaff(req.getStaffId(), sid);
        StoreRoom room = req.getRoomId() == null ? null : requireRoom(req.getRoomId(), sid);
        int duration = normalizeDuration(req.getDurationMinutes(), pkg.getDurationMinutes());
        LocalTime end = req.getStartTime().plusMinutes(duration);
        checkWindow(sid, req.getAppointDate(), req.getStartTime(), end, req.getStaffId());

        queryMapper.lockStaff(req.getStaffId());
        if (room != null) {
            queryMapper.lockRoom(room.getId());
        }
        checkConflict(req.getStaffId(), room == null ? null : room.getId(),
                req.getAppointDate(), req.getStartTime(), end, id);

        AuditContext.setOldValue("no=" + old.getAppointmentNo() + ", date=" + old.getAppointDate()
                + ", time=" + old.getStartTime() + "-" + old.getEndTime()
                + ", staff=" + old.getStaffName() + ", room=" + old.getRoomName());
        int rows = appointmentMapper.update(null, new UpdateWrapper<Appointment>()
                .eq("id", id).eq("status", "BOOKED")
                .set("member_id", req.getMemberId())
                .set("customer_name", req.getCustomerName().trim())
                .set("customer_phone", blankToNull(req.getCustomerPhone()))
                .set("package_id", pkg.getId())
                .set("package_name", pkg.getPackageName())
                .set("duration_minutes", duration)
                .set("price", pkg.getPrice() == null ? BigDecimal.ZERO : pkg.getPrice())
                .set("staff_id", staff.getId())
                .set("staff_name", staff.getStaffName())
                .set("room_id", room == null ? null : room.getId())
                .set("room_name", room == null ? null : room.getRoomName())
                .set("appoint_date", req.getAppointDate())
                .set("start_time", req.getStartTime())
                .set("end_time", end)
                .set("remark", blankToNull(req.getRemark()))
                .set("updated_at", OffsetDateTime.now()));
        if (rows == 0) {
            throw new BizException(40005, "预约状态已变化，请刷新后重试");
        }
    }

    // ---------- 状态流转 ----------

    @Audit(type = "APPOINTMENT_STATUS_CHANGE")
    public void changeStatus(Long id, String action, String reason) {
        Appointment old = requireAppointment(id);
        String act = action == null ? "" : action.trim().toUpperCase();
        String target;
        List<String> expected = new ArrayList<>();
        UpdateWrapper<Appointment> wrapper = new UpdateWrapper<Appointment>().eq("id", id);
        OffsetDateTime now = OffsetDateTime.now();
        switch (act) {
            case "ARRIVE" -> {
                target = "ARRIVED";
                expected.add("BOOKED");
                wrapper.set("arrived_at", now);
            }
            case "START" -> {
                target = "SERVING";
                expected.add("ARRIVED");
                wrapper.set("started_at", now);
            }
            case "COMPLETE" -> {
                target = "COMPLETED";
                expected.add("SERVING");
                wrapper.set("completed_at", now);
            }
            case "CANCEL" -> {
                if (reason == null || reason.isBlank()) {
                    throw new BizException(40001, "取消预约必须填写原因");
                }
                target = "CANCELLED";
                expected.add("BOOKED");
                expected.add("ARRIVED");
                wrapper.set("cancel_reason", reason.trim()).set("cancelled_at", now);
            }
            case "NO_SHOW" -> {
                target = "NO_SHOW";
                expected.add("BOOKED");
            }
            default -> throw new BizException(40001, "不支持的状态操作");
        }
        AuditContext.setOldValue("no=" + old.getAppointmentNo() + ", status=" + old.getStatus());
        int rows = appointmentMapper.update(null, wrapper
                .in("status", expected)
                .set("status", target)
                .set("updated_at", now));
        if (rows == 0) {
            throw new BizException(40004, "当前状态不允许该操作，或预约状态已变化");
        }
    }

    // ---------- 核销回写 ----------

    /** 核销成功后回写预约单，建立核销单关联（完成后去核销） */
    @Audit(type = "APPOINTMENT_WRITEOFF_LINK")
    public void linkWriteoff(Long appointmentId, Long writeoffId, Long storeId) {
        Appointment old = requireAppointment(appointmentId);
        if (!old.getStoreId().equals(storeId)) {
            throw new BizException(40001, "预约与核销单不属于同一门店");
        }
        if (writeoffId.equals(old.getWriteoffId())) {
            return;
        }
        if (old.getWriteoffId() != null) {
            throw new BizException(40004, "该预约已关联核销单，不能重复核销");
        }
        if (!"COMPLETED".equals(old.getStatus())) {
            throw new BizException(40004, "仅已完成的预约可关联核销");
        }
        AuditContext.setOldValue("no=" + old.getAppointmentNo() + ", writeoffId=null");
        int rows = appointmentMapper.update(null, new UpdateWrapper<Appointment>()
                .eq("id", appointmentId)
                .isNull("writeoff_id")
                .set("writeoff_id", writeoffId)
                .set("updated_at", OffsetDateTime.now()));
        if (rows == 0) {
            throw new BizException(40005, "预约已关联核销单，请刷新后重试");
        }
    }

    // ---------- 可用时段 ----------

    public List<SlotVO> availability(LocalDate date, Long staffId, Integer duration, Long roomId, Long storeId) {
        if (staffId == null) {
            throw new BizException(40001, "请选择美容师");
        }
        LocalDate day = date == null ? LocalDate.now() : date;
        int minutes = normalizeDuration(duration, 60);
        Long sid = resourceService.resolveStoreId(storeId);
        requireStaff(staffId, sid);
        StoreRoom room = roomId == null ? null : requireRoom(roomId, sid);

        StoreBusinessHour hour = hourOf(sid, day);
        if (Boolean.TRUE.equals(hour.getClosed())) {
            return List.of();
        }
        LocalTime open = hour.getOpenTime();
        LocalTime close = hour.getCloseTime();
        List<AppointmentVO> existing = queryMapper.selectCalendar(sid, day, day);

        List<LocalTime[]> ranges = new ArrayList<>();
        List<StoreStaffSchedule> shifts = resourceService.shiftsOf(staffId, day);
        if (shifts.isEmpty()) {
            ranges.add(new LocalTime[]{open, close});
        } else {
            for (StoreStaffSchedule shift : shifts) {
                LocalTime s = shift.getStartTime().isBefore(open) ? open : shift.getStartTime();
                LocalTime e = shift.getEndTime().isAfter(close) ? close : shift.getEndTime();
                if (e.isAfter(s)) {
                    ranges.add(new LocalTime[]{s, e});
                }
            }
        }

        List<SlotVO> slots = new ArrayList<>();
        for (LocalTime[] range : ranges) {
            LocalTime start = range[0];
            while (!start.plusMinutes(minutes).isAfter(range[1])) {
                LocalTime end = start.plusMinutes(minutes);
                final LocalTime slotStart = start;
                boolean conflict = existing.stream().anyMatch(a ->
                        occupies(a.getStatus())
                                && (staffId.equals(a.getStaffId())
                                || (room != null && room.getId().equals(a.getRoomId())))
                                && a.getStartTime().isBefore(end) && a.getEndTime().isAfter(slotStart));
                if (!conflict) {
                    SlotVO slot = new SlotVO();
                    slot.setStartTime(start.format(TIME_FMT));
                    slot.setEndTime(end.format(TIME_FMT));
                    slots.add(slot);
                }
                start = start.plusMinutes(SLOT_MINUTES);
            }
        }
        return slots;
    }

    // ---------- 内部校验 ----------

    private void validateBase(AppointReq req) {
        if (req.getRequestNo() == null || req.getRequestNo().isBlank()) {
            throw new BizException(40001, "缺少幂等号 requestNo");
        }
        if (req.getCustomerName() == null || req.getCustomerName().isBlank()) {
            throw new BizException(40001, "请填写顾客姓名");
        }
        if (req.getStaffId() == null) {
            throw new BizException(40001, "请选择美容师");
        }
        if (req.getPackageId() == null) {
            throw new BizException(40001, "请选择套餐");
        }
        if (req.getAppointDate() == null || req.getStartTime() == null) {
            throw new BizException(40001, "请选择预约日期与时间");
        }
    }

    private int normalizeDuration(Integer requested, Integer fallback) {
        int minutes = requested == null ? (fallback == null ? 60 : fallback) : requested;
        if (minutes < 15 || minutes > 480 || minutes % 5 != 0) {
            throw new BizException(40001, "预约时长需为 15-480 分钟且以 5 分钟为步进");
        }
        return minutes;
    }

    private StaffOptionVO requireStaff(Long staffId, Long storeId) {
        StaffOptionVO staff = queryMapper.selectStaffRow(staffId);
        if (staff == null || !storeId.equals(staff.getStoreId())) {
            throw new BizException(40001, "美容师不存在或不属于当前门店");
        }
        if (!"ENABLED".equals(staff.getStatus())) {
            throw new BizException(40002, "该美容师已停用，不能预约");
        }
        return staff;
    }

    private StoreRoom requireRoom(Long roomId, Long storeId) {
        StoreRoom room = resourceService.rooms(storeId, true).stream()
                .filter(r -> roomId.equals(r.getId())).findFirst().orElse(null);
        if (room == null) {
            throw new BizException(40001, "房间/床位不存在或已停用");
        }
        return room;
    }

    /** 营业时间 + 员工班次校验；未排班时按营业时间兜底 */
    private void checkWindow(Long storeId, LocalDate date, LocalTime start, LocalTime end, Long staffId) {
        if (!end.isAfter(start)) {
            throw new BizException(40001, "预约结束时间需晚于开始时间");
        }
        StoreBusinessHour hour = hourOf(storeId, date);
        if (Boolean.TRUE.equals(hour.getClosed())) {
            throw new BizException(40001, "当日门店休息，不能预约");
        }
        if (start.isBefore(hour.getOpenTime()) || end.isAfter(hour.getCloseTime())) {
            throw new BizException(40001, "预约时间需在营业时间 "
                    + hour.getOpenTime().format(TIME_FMT) + "-" + hour.getCloseTime().format(TIME_FMT) + " 内");
        }
        List<StoreStaffSchedule> shifts = resourceService.shiftsOf(staffId, date);
        if (!shifts.isEmpty() && shifts.stream().noneMatch(s ->
                !start.isBefore(s.getStartTime()) && !end.isAfter(s.getEndTime()))) {
            throw new BizException(40001, "预约时间不在该美容师班次内");
        }
    }

    private StoreBusinessHour hourOf(Long storeId, LocalDate date) {
        int weekday = date.getDayOfWeek().getValue();
        return resourceService.businessHours(storeId).stream()
                .filter(h -> h.getWeekday() != null && h.getWeekday() == weekday)
                .findFirst().orElseThrow(() -> new BizException(40001, "未配置营业时间"));
    }

    private void checkConflict(Long staffId, Long roomId, LocalDate date,
                               LocalTime start, LocalTime end, Long excludeId) {
        if (queryMapper.countStaffConflict(staffId, date, start, end, excludeId) > 0) {
            throw new BizException(40005, "该美容师时段已被占用，请更换时间或美容师");
        }
        if (roomId != null && queryMapper.countRoomConflict(roomId, date, start, end, excludeId) > 0) {
            throw new BizException(40005, "该房间/床位时段已被占用，请更换时间或房间");
        }
    }

    private Appointment requireAppointment(Long id) {
        Appointment appointment = appointmentMapper.selectById(id);
        if (appointment == null) {
            throw new BizException(40001, "预约不存在或无权访问");
        }
        return appointment;
    }

    private void apply(Appointment appointment, AppointReq req, Long storeId, Store store,
                       StorePackage pkg, StaffOptionVO staff, StoreRoom room, int duration, LocalTime end) {
        appointment.setStoreId(storeId);
        appointment.setFranchiseeId(store.getFranchiseeId());
        appointment.setMemberId(req.getMemberId());
        appointment.setCustomerName(req.getCustomerName().trim());
        appointment.setCustomerPhone(blankToNull(req.getCustomerPhone()));
        appointment.setPackageId(pkg.getId());
        appointment.setPackageName(pkg.getPackageName());
        appointment.setDurationMinutes(duration);
        appointment.setPrice(pkg.getPrice() == null ? BigDecimal.ZERO : pkg.getPrice());
        appointment.setStaffId(staff.getId());
        appointment.setStaffName(staff.getStaffName());
        appointment.setRoomId(room == null ? null : room.getId());
        appointment.setRoomName(room == null ? null : room.getRoomName());
        appointment.setAppointDate(req.getAppointDate());
        appointment.setStartTime(req.getStartTime());
        appointment.setEndTime(end);
        appointment.setRemark(blankToNull(req.getRemark()));
    }

    /** 单号 AP+yyyyMMdd+4 位；请求幂等号重复时直接返回既有预约 */
    private void insertWithNo(Appointment appointment, String requestNo) {
        String datePart = LocalDate.now().format(DATE_PART);
        int seq = appointmentMapper.maxSeq(datePart) + 1;
        for (int attempt = 0; attempt < 30; attempt++) {
            appointment.setAppointmentNo("AP" + datePart + String.format("%04d", seq));
            appointment.setRequestNo(requestNo);
            try {
                appointmentMapper.insert(appointment);
                return;
            } catch (DuplicateKeyException e) {
                Appointment exists = appointmentMapper.selectOne(Wrappers.<Appointment>lambdaQuery()
                        .eq(Appointment::getRequestNo, requestNo));
                if (exists != null) {
                    appointment.setId(exists.getId());
                    return;
                }
                seq++;
            }
        }
        throw new BizException(40005, "预约单号生成并发冲突，请重试");
    }

    private boolean occupies(String status) {
        return "BOOKED".equals(status) || "ARRIVED".equals(status) || "SERVING".equals(status);
    }

    private String normalizeSource(String source) {
        return switch (source == null ? "" : source.toUpperCase()) {
            case "PHONE" -> "PHONE";
            case "WALK_IN" -> "WALK_IN";
            default -> "STORE";
        };
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    // ---------- 请求/响应 ----------

    @Data
    public static class AppointReq {
        private Long storeId;
        private String requestNo;
        private Long memberId;
        private String customerName;
        private String customerPhone;
        private Long packageId;
        private Integer durationMinutes;
        private Long staffId;
        private Long roomId;
        private LocalDate appointDate;
        private LocalTime startTime;
        private String source;
        private String remark;
    }

    @Data
    public static class StatusReq {
        /** ARRIVE / START / COMPLETE / CANCEL / NO_SHOW */
        private String action;
        private String reason;
    }

    @Data
    public static class SlotVO {
        private String startTime;
        private String endTime;
    }
}
