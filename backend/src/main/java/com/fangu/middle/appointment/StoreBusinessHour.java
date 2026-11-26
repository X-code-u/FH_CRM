package com.fangu.middle.appointment;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalTime;
import java.time.OffsetDateTime;

/** 门店营业时间：每个门店 7 行（周一至周日） */
@Data
@TableName("store_business_hour")
public class StoreBusinessHour {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long storeId;
    private Long franchiseeId;
    /** 1-7，周一至周日 */
    private Integer weekday;
    private LocalTime openTime;
    private LocalTime closeTime;
    /** true=休息 */
    private Boolean closed;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
