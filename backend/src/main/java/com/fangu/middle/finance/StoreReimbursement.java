package com.fangu.middle.finance;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** 门店月度报销单 */
@Data
@TableName("store_reimbursement")
public class StoreReimbursement {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String reimbursementNo;
    private Long storeId;
    private Long franchiseeId;
    /** 报销月份 yyyy-MM */
    private String reimburseMonth;
    private String itemName;
    private BigDecimal amount;
    private String remark;
    /** PENDING 待审核 / CONFIRMED 已通过 / CANCELLED 已驳回 */
    private String status;
    private String rejectReason;
    private Long reviewedBy;
    private OffsetDateTime reviewedAt;
    private Long createdBy;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
