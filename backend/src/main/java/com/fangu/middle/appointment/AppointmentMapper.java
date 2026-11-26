package com.fangu.middle.appointment;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AppointmentMapper extends BaseMapper<Appointment> {

    /** 当日预约单号流水最大值（单号格式 AP + yyyyMMdd + 4 位流水） */
    @Select("SELECT COALESCE(MAX(CAST(SUBSTRING(appointment_no, 11) AS SIGNED)), 0) FROM appointment "
            + "WHERE appointment_no LIKE CONCAT('AP', #{datePart}, '%')")
    int maxSeq(@Param("datePart") String datePart);
}
