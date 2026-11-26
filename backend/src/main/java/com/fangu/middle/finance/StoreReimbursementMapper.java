package com.fangu.middle.finance;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface StoreReimbursementMapper extends BaseMapper<StoreReimbursement> {

    /** 当月单号流水最大值（单号格式 BX + yyyyMM + 4 位流水） */
    @Select("SELECT COALESCE(MAX(CAST(SUBSTRING(reimbursement_no, 9) AS SIGNED)), 0) "
            + "FROM store_reimbursement WHERE reimbursement_no LIKE CONCAT('BX', #{monthPart}, '%')")
    int maxSeq(@Param("monthPart") String monthPart);

    /** 审核通过：条件更新兜底并发，仅 PENDING 可流转 */
    @Update("UPDATE store_reimbursement SET status = 'CONFIRMED', reviewed_by = #{userId}, "
            + "reviewed_at = now(), updated_at = now() WHERE id = #{id} AND status = 'PENDING'")
    int approveIfPending(@Param("id") Long id, @Param("userId") Long userId);

    /** 驳回：条件更新兜底并发，仅 PENDING 可流转 */
    @Update("UPDATE store_reimbursement SET status = 'CANCELLED', reject_reason = #{reason}, "
            + "reviewed_by = #{userId}, reviewed_at = now(), updated_at = now() "
            + "WHERE id = #{id} AND status = 'PENDING'")
    int rejectIfPending(@Param("id") Long id, @Param("userId") Long userId, @Param("reason") String reason);
}
