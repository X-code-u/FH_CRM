package com.fangu.middle.member;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** 会员卡流水：开卡与每次耗卡都追加一条，记录变动后余额/剩余次数 */
@Data
@TableName("member_card_flow")
public class MemberCardFlow {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long cardId;
    private Long storeId;
    private Long franchiseeId;
    /** OPEN 开卡 / CONSUME 耗卡 */
    private String flowType;
    private Integer timesChange;
    private Integer giftTimesChange;
    private BigDecimal amountChange;
    private BigDecimal balanceAfter;
    private Integer remainTimesAfter;
    private Integer remainGiftTimesAfter;
    private String serviceName;
    private String beautician;
    private String bizNo;
    private String requestNo;
    private String remark;
    private Long createdBy;
    private OffsetDateTime createdAt;
}
