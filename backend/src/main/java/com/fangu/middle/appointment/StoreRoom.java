package com.fangu.middle.appointment;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

/** 门店房间/床位：预约的可选冲突资源 */
@Data
@TableName("store_room")
public class StoreRoom {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long storeId;
    private Long franchiseeId;
    private String roomName;
    /** ROOM 房间 / BED 床位 */
    private String roomType;
    /** ENABLED / DISABLED */
    private String status;
    private Integer sortNo;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
