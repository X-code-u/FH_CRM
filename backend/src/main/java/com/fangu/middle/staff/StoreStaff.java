package com.fangu.middle.staff;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

/** 门店人员：店长 / 美容师 */
@Data
@TableName("store_staff")
public class StoreStaff {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long storeId;
    private Long franchiseeId;
    private String staffName;
    /** MANAGER 店长 / BEAUTICIAN 美容师 */
    private String roleType;
    private String phone;
    /** ENABLED 在职 / DISABLED 停用 */
    private String status;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
