package com.fangu.middle.report;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** 供货对账：加盟商/门店/物料三维汇总（仅统计已确认销货单） */
@Data
public class ReconciliationVO {
    /** 单据数量 */
    private Long orderCount;
    /** 涉及门店数 */
    private Long storeCount;
    /** 涉及加盟商数 */
    private Long franchiseeCount;
    /** 供货总金额 */
    private BigDecimal totalAmount;
    /** 按加盟商汇总 */
    private List<FranchiseeSummaryVO> franchisees;
    /** 按门店汇总 */
    private List<StoreSummaryVO> stores;
    /** 按物料汇总 */
    private List<MaterialSummaryVO> materials;

    @Data
    public static class FranchiseeSummaryVO {
        private Long franchiseeId;
        private String franchiseeCode;
        private String franchiseeName;
        private Long orderCount;
        private BigDecimal totalAmount;
    }

    @Data
    public static class StoreSummaryVO {
        private Long storeId;
        private String storeCode;
        private String storeName;
        private String franchiseeName;
        private Long orderCount;
        private BigDecimal totalAmount;
    }

    @Data
    public static class MaterialSummaryVO {
        private Long materialId;
        private String materialName;
        private String spec;
        private String unit;
        private BigDecimal totalQty;
        private BigDecimal totalAmount;
    }

    @Data
    public static class DetailVO {
        private String orderNo;
        private String orderDate;
        private String storeName;
        private String franchiseeName;
        private String materialName;
        private String spec;
        private String unit;
        private BigDecimal qty;
        private BigDecimal price;
        private BigDecimal amount;
        private String confirmedAt;
    }
}
