package com.fangu.middle.member;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/** 会员卡：开卡时快照卡项内容，调价不回溯；仅限开卡门店使用 */
@Data
@TableName("member_card")
public class MemberCard {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String cardNo;
    private Long memberId;
    private String memberName;
    private String memberPhone;
    private Long storeId;
    private Long franchiseeId;
    private Long productId;
    private String productName;
    /** 开卡时快照 */
    private String cardType;
    private BigDecimal facePrice;
    /** CASH / WECHAT / ALIPAY / CARD */
    private String paymentMethod;
    private BigDecimal initAmount;
    private BigDecimal initGiftAmount;
    private BigDecimal balance;
    private Integer totalTimes;
    private Integer giftTimes;
    private Integer remainTimes;
    private Integer remainGiftTimes;
    /** ACTIVE / EXPIRED / CLOSED */
    private String status;
    private LocalDate expireDate;
    private OffsetDateTime openedAt;
    private Long openedBy;
    private String requestNo;
    private String remark;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
