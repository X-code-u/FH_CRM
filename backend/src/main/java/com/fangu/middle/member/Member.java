package com.fangu.middle.member;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/** 会员（顾客）档案：手机号全品牌唯一，归属开卡门店 */
@Data
@TableName("member")
public class Member {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String memberNo;
    private Long storeId;
    private Long franchiseeId;
    private String name;
    private String phone;
    private String gender;
    private LocalDate birthday;
    private String source;
    private String beautician;
    private String remark;
    /** ENABLED / DISABLED */
    private String status;
    private Long createdBy;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
