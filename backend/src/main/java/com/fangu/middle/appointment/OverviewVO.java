package com.fangu.middle.appointment;

import lombok.Data;

import java.math.BigDecimal;

/** 预约经营总览：今日预约数、到店率、爽约率 */
@Data
public class OverviewVO {
    private String date;
    private int total;
    private int arrived;
    private int completed;
    private int noShow;
    /** 占用时段中的预约（BOOKED/ARRIVED/SERVING） */
    private int active;
    private BigDecimal arrivedRate;
    private BigDecimal noShowRate;
}
