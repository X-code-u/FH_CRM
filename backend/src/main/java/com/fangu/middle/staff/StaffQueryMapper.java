package com.fangu.middle.staff;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface StaffQueryMapper {

    /** 人员列表：数据权限拦截器按 store_id / franchisee_id 追加条件 */
    @Select("<script>"
            + "SELECT t.id, t.store_id AS storeId, s.name AS storeName, t.staff_name AS staffName, "
            + "t.role_type AS roleType, t.phone, t.status, t.created_at AS createdAt "
            + "FROM store_staff t LEFT JOIN store s ON s.id = t.store_id "
            + "WHERE 1 = 1 "
            + "<if test='keyword != null and keyword != \"\"'>"
            + "AND (t.staff_name LIKE CONCAT('%', #{keyword}, '%') OR t.phone LIKE CONCAT('%', #{keyword}, '%')) "
            + "</if>"
            + "<if test='roleType != null and roleType != \"\"'>AND t.role_type = #{roleType} </if>"
            + "<if test='status != null and status != \"\"'>AND t.status = #{status} </if>"
            + "ORDER BY t.id ASC"
            + "</script>")
    IPage<StaffVO> selectPage(IPage<StaffVO> page,
                              @Param("keyword") String keyword,
                              @Param("roleType") String roleType,
                              @Param("status") String status);
}
