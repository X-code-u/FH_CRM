package com.fangu.middle.appointment;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** 预约日历数据：营业时间 + 员工 + 排班 + 房间 + 预约 */
@Data
public class CalendarVO {
    private Long storeId;
    private String storeName;
    private String view;
    private String startDate;
    private String endDate;
    private List<StoreBusinessHour> hours;
    private List<StaffOptionVO> staff;
    private List<StoreStaffSchedule> schedules;
    private List<StoreRoom> rooms;
    private List<AppointmentVO> appointments;
}
