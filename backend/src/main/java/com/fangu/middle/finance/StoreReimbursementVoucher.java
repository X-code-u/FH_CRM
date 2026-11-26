package com.fangu.middle.finance;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.OffsetDateTime;

/** 报销凭证（发票图片/PDF） */
@Data
@TableName("store_reimbursement_voucher")
public class StoreReimbursementVoucher {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reimbursementId;
    private Long storeId;
    private Long franchiseeId;
    private String fileUrl;
    private String fileName;
    private OffsetDateTime createdAt;
}
