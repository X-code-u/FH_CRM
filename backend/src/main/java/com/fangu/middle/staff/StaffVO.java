package com.fangu.middle.staff;

import lombok.Data;

import java.time.OffsetDateTime;

@Data
public class StaffVO {
    private Long id;
    private Long storeId;
    private String storeName;
    private String staffName;
    /** MANAGER 店长 / BEAUTICIAN 美容师 */
    private String roleType;
    private String phone;
    private String status;
    private OffsetDateTime createdAt;
}
