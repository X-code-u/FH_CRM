package com.fangu.middle.appointment;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 预约查询：只以单表作为首个 FROM，避免数据权限拦截器追加的归属列在联表时出现歧义。
 * 门店名称用相关子查询带出。
 */
@Mapper
public interface AppointmentQueryMapper {

    /** 并发控制：锁住美容师行，串行化同一资源的建单 */
    @Select("SELECT id FROM store_staff WHERE id = #{staffId} FOR UPDATE")
    Long lockStaff(@Param("staffId") Long staffId);

    /** 并发控制：锁住房间行 */
    @Select("SELECT id FROM store_room WHERE id = #{roomId} FOR UPDATE")
    Long lockRoom(@Param("roomId") Long roomId);

    @Select("SELECT id, store_id AS storeId, staff_name AS staffName, role_type AS roleType, status "
            + "FROM store_staff WHERE id = #{staffId}")
    StaffOptionVO selectStaffRow(@Param("staffId") Long staffId);

    /** 门店可预约美容师（在职） */
    @Select("SELECT id, staff_name AS staffName, role_type AS roleType, status, store_id AS storeId "
            + "FROM store_staff WHERE store_id = #{storeId} AND status = 'ENABLED' "
            + "AND role_type = 'BEAUTICIAN' ORDER BY id")
    List<StaffOptionVO> selectStaff(@Param("storeId") Long storeId);

    @Select("<script>"
            + "SELECT COUNT(*) FROM appointment WHERE staff_id = #{staffId} AND appoint_date = #{date} "
            + "AND status IN ('BOOKED', 'ARRIVED', 'SERVING') "
            + "AND start_time &lt; #{endTime} AND end_time &gt; #{startTime} "
            + "<if test='excludeId != null'>AND id != #{excludeId} </if>"
            + "FOR UPDATE"
            + "</script>")
    int countStaffConflict(@Param("staffId") Long staffId,
                           @Param("date") LocalDate date,
                           @Param("startTime") LocalTime startTime,
                           @Param("endTime") LocalTime endTime,
                           @Param("excludeId") Long excludeId);

    @Select("<script>"
            + "SELECT COUNT(*) FROM appointment WHERE room_id = #{roomId} AND appoint_date = #{date} "
            + "AND status IN ('BOOKED', 'ARRIVED', 'SERVING') "
            + "AND start_time &lt; #{endTime} AND end_time &gt; #{startTime} "
            + "<if test='excludeId != null'>AND id != #{excludeId} </if>"
            + "FOR UPDATE"
            + "</script>")
    int countRoomConflict(@Param("roomId") Long roomId,
                          @Param("date") LocalDate date,
                          @Param("startTime") LocalTime startTime,
                          @Param("endTime") LocalTime endTime,
                          @Param("excludeId") Long excludeId);

    @Select("SELECT a.id, a.appointment_no AS appointmentNo, a.member_id AS memberId, "
            + "a.customer_name AS customerName, a.customer_phone AS customerPhone, "
            + "a.package_id AS packageId, a.package_name AS packageName, "
            + "a.duration_minutes AS durationMinutes, a.price, a.staff_id AS staffId, "
            + "a.staff_name AS staffName, a.room_id AS roomId, a.room_name AS roomName, "
            + "a.appoint_date AS appointDate, a.start_time AS startTime, a.end_time AS endTime, "
            + "a.status, a.source, a.remark, a.store_id AS storeId, "
            + "(SELECT s.name FROM store s WHERE s.id = a.store_id) AS storeName "
            + "FROM appointment a "
            + "WHERE a.store_id = #{storeId} AND a.appoint_date BETWEEN #{startDate} AND #{endDate} "
            + "ORDER BY a.appoint_date, a.start_time, a.staff_id")
    List<AppointmentVO> selectCalendar(@Param("storeId") Long storeId,
                                       @Param("startDate") LocalDate startDate,
                                       @Param("endDate") LocalDate endDate);

    @Select("<script>"
            + "SELECT a.id, a.appointment_no AS appointmentNo, a.member_id AS memberId, "
            + "a.customer_name AS customerName, a.customer_phone AS customerPhone, "
            + "a.package_id AS packageId, a.package_name AS packageName, "
            + "a.duration_minutes AS durationMinutes, a.price, a.staff_id AS staffId, "
            + "a.staff_name AS staffName, a.room_id AS roomId, a.room_name AS roomName, "
            + "a.appoint_date AS appointDate, a.start_time AS startTime, a.end_time AS endTime, "
            + "a.status, a.source, a.remark, a.cancel_reason AS cancelReason, a.writeoff_id AS writeoffId, "
            + "a.store_id AS storeId, (SELECT s.name FROM store s WHERE s.id = a.store_id) AS storeName, "
            + "a.created_at AS createdAt "
            + "FROM appointment a WHERE 1 = 1 "
            + "<if test='startDate != null'>AND a.appoint_date &gt;= #{startDate} </if>"
            + "<if test='endDate != null'>AND a.appoint_date &lt;= #{endDate} </if>"
            + "<if test='status != null and status != \"\"'>AND a.status = #{status} </if>"
            + "<if test='staffId != null'>AND a.staff_id = #{staffId} </if>"
            + "<if test='keyword != null and keyword != \"\"'>"
            + "AND (a.customer_name LIKE CONCAT('%', #{keyword}, '%') "
            + "OR a.customer_phone LIKE CONCAT('%', #{keyword}, '%') "
            + "OR a.appointment_no LIKE CONCAT('%', #{keyword}, '%')) </if>"
            + "ORDER BY a.appoint_date DESC, a.start_time DESC, a.id DESC"
            + "</script>")
    IPage<AppointmentVO> selectPage(IPage<AppointmentVO> page,
                                    @Param("startDate") LocalDate startDate,
                                    @Param("endDate") LocalDate endDate,
                                    @Param("status") String status,
                                    @Param("staffId") Long staffId,
                                    @Param("keyword") String keyword);

    @Select("SELECT writeoff_no FROM store_writeoff WHERE id = #{writeoffId}")
    String selectWriteoffNo(@Param("writeoffId") Long writeoffId);

    /** 统计字段：total 总数、arrived 到店（含服务中/已完成）、completed 完成、noShow 爽约、active 占用中 */
    @Select("<script>"
            + "SELECT COUNT(*) AS total, "
            + "COALESCE(SUM(CASE WHEN status IN ('ARRIVED', 'SERVING', 'COMPLETED') THEN 1 ELSE 0 END), 0) AS arrived, "
            + "COALESCE(SUM(CASE WHEN status = 'COMPLETED' THEN 1 ELSE 0 END), 0) AS completed, "
            + "COALESCE(SUM(CASE WHEN status = 'NO_SHOW' THEN 1 ELSE 0 END), 0) AS noShow, "
            + "COALESCE(SUM(CASE WHEN status IN ('BOOKED', 'ARRIVED', 'SERVING') THEN 1 ELSE 0 END), 0) AS active "
            + "FROM appointment WHERE appoint_date = #{date} "
            + "<if test='storeId != null'>AND store_id = #{storeId} </if>"
            + "</script>")
    OverviewVO selectOverview(@Param("date") LocalDate date, @Param("storeId") Long storeId);
}
