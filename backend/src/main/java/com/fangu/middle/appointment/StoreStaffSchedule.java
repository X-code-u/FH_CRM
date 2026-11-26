package com.fangu.middle.appointment;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;

/** 员工排班：按天维护，可一天多班 */
@Data
@TableName("store_staff_schedule")
public class StoreStaffSchedule {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long storeId;
    private Long franchiseeId;
    private Long staffId;
    private LocalDate workDate;
    private LocalTime startTime;
    private LocalTime endTime;
    /** WORK 上班 / REST 休息 */
    private String status;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
