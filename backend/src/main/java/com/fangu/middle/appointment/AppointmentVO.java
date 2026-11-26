package com.fangu.middle.appointment;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;

/** 预约展示对象：列表/日历/详情共用 */
@Data
public class AppointmentVO {
    private Long id;
    private String appointmentNo;
    private String requestNo;
    private Long storeId;
    private String storeName;
    private Long memberId;
    private String customerName;
    private String customerPhone;
    private Long packageId;
    private String packageName;
    private Integer durationMinutes;
    private BigDecimal price;
    private Long staffId;
    private String staffName;
    private Long roomId;
    private String roomName;
    private LocalDate appointDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private String status;
    private String source;
    private String remark;
    private String cancelReason;
    private Long writeoffId;
    /** 关联核销单号（完成后去核销回写） */
    private String writeoffNo;
    private OffsetDateTime arrivedAt;
    private OffsetDateTime startedAt;
    private OffsetDateTime completedAt;
    private OffsetDateTime cancelledAt;
    private OffsetDateTime createdAt;
}
