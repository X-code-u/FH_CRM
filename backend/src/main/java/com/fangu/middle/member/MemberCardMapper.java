package com.fangu.middle.member;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface MemberCardMapper extends BaseMapper<MemberCard> {

    /** 耗卡前锁定会员卡，避免并发超扣；数据权限拦截器仍会追加门店条件 */
    @Select("SELECT * FROM member_card WHERE id = #{id} FOR UPDATE")
    MemberCard selectForUpdate(@Param("id") Long id);
}
