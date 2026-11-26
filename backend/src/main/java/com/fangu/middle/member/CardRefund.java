package com.fangu.middle.member;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** 退卡申请：门店提交后卡冻结，总部审批通过后关卡清零，驳回恢复原状态 */
@Data
@TableName("card_refund")
public class CardRefund {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String refundNo;
    private Long cardId;
    private String cardNo;
    private Long memberId;
    private String memberName;
    private String memberPhone;
    private Long storeId;
    private Long franchiseeId;
    /** TIMES / SAVED_VALUE */
    private String cardType;
    private String productName;
    private BigDecimal facePrice;
    private Integer remainTimes;
    private Integer remainGiftTimes;
    private BigDecimal unitPrice;
    private BigDecimal balance;
    private BigDecimal initGiftAmount;
    private BigDecimal refundAmount;
    private String prevStatus;
    private String reason;
    /** PENDING / CONFIRMED / REJECTED */
    private String status;
    private String rejectReason;
    private String requestNo;
    private Long createdBy;
    private Long reviewedBy;
    private OffsetDateTime reviewedAt;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
