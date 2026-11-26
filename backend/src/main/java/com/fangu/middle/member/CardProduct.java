package com.fangu.middle.member;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** 卡项目录：总部统一维护售价与提成比例，门店不可改价 */
@Data
@TableName("card_product")
public class CardProduct {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String productCode;
    private String productName;
    /** TIMES 次卡 / SAVED_VALUE 储值卡 */
    private String cardType;
    private BigDecimal facePrice;
    private BigDecimal baseAmount;
    private BigDecimal giftAmount;
    private Integer totalTimes;
    private Integer giftTimes;
    private Integer validMonths;
    /** 开卡提成比例（%） */
    private BigDecimal commissionRate;
    /** 耗卡提成比例（%） */
    private BigDecimal serviceCommissionRate;
    /** ENABLED / DISABLED */
    private String status;
    private String remark;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
