package com.fangu.middle.appointment;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;

/** 预约单：不可删除，状态机流转，价格写快照 */
@Data
@TableName("appointment")
public class Appointment {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String appointmentNo;
    /** 创建幂等号 */
    private String requestNo;
    private Long storeId;
    private Long franchiseeId;
    private Long memberId;
    private String customerName;
    private String customerPhone;
    private Long packageId;
    private String packageName;
    private Integer durationMinutes;
    /** 套餐价格快照 */
    private BigDecimal price;
    private Long staffId;
    private String staffName;
    private Long roomId;
    private String roomName;
    private LocalDate appointDate;
    private LocalTime startTime;
    private LocalTime endTime;
    /** BOOKED / ARRIVED / SERVING / COMPLETED / CANCELLED / NO_SHOW */
    private String status;
    /** STORE / PHONE / WALK_IN */
    private String source;
    private String remark;
    private String cancelReason;
    private Long writeoffId;
    private OffsetDateTime arrivedAt;
    private OffsetDateTime startedAt;
    private OffsetDateTime completedAt;
    private OffsetDateTime cancelledAt;
    private Long createdBy;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
