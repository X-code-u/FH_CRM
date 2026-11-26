package com.fangu.middle.member;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface CardRefundMapper extends BaseMapper<CardRefund> {

    /** 审批通过：条件更新兜底并发，仅 PENDING 可流转 */
    @Update("UPDATE card_refund SET status = 'CONFIRMED', reviewed_by = #{userId}, "
            + "reviewed_at = now(), updated_at = now() WHERE id = #{id} AND status = 'PENDING'")
    int approveIfPending(@Param("id") Long id, @Param("userId") Long userId);

    /** 驳回：条件更新兜底并发，仅 PENDING 可流转 */
    @Update("UPDATE card_refund SET status = 'REJECTED', reject_reason = #{reason}, "
            + "reviewed_by = #{userId}, reviewed_at = now(), updated_at = now() "
            + "WHERE id = #{id} AND status = 'PENDING'")
    int rejectIfPending(@Param("id") Long id, @Param("userId") Long userId, @Param("reason") String reason);
}
