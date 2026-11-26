package com.fangu.middle.stock;

import lombok.Data;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** 出入库流水（采购入库 / 核销出库） */
@Data
public class StockFlowVO {
    private Long id;
    private Long storeId;
    private String storeName;
    private Long materialId;
    private String materialName;
    private String spec;
    private String unit;
    /** SALE_IN 采购入库 / WRITE_OFF 核销出库 */
    private String flowType;
    private BigDecimal qty;
    private String requestNo;
    /** 关联单号：采购单号或核销单号 */
    private String relateNo;
    private OffsetDateTime createdAt;
}
