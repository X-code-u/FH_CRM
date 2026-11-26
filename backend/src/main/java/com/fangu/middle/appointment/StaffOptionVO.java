package com.fangu.middle.appointment;

import lombok.Data;

/** 门店员工选项（预约泳道与美容师选择） */
@Data
public class StaffOptionVO {
    private Long id;
    private String staffName;
    private String roleType;
    private String status;
    private Long storeId;
}
