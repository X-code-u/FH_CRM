package com.fangu.middle.report;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 供货大盘（需求文档 4.9）：总部视图与加盟商视图共用一套结构，
 * 由 viewType 区分展示重点，指标按数据权限自动裁剪。
 */
@Data
public class SupplyDashboardVO {
    /** HQ=总部视图，FRANCHISEE=加盟商视图，STORE=门店账号（按加盟商视图裁剪） */
    private String viewType;

    /** 总部：正常状态加盟商数量 */
    private Long franchiseeNormal;
    /** 总部：冻结状态加盟商数量 */
    private Long franchiseeFrozen;
    /** 总部：加盟门店数量 */
    private Long storeJoin;
    /** 总部：直营门店数量 */
    private Long storeDirect;
    /** 启用门店数量 */
    private Long storeActive;
    /** 停用门店数量 */
    private Long storeInactive;

    /** 本期供货单数（按单据日期统计已确认单据） */
    private Long orderCount;
    /** 本期供货金额 */
    private BigDecimal totalAmount;

    /** 待确认单据数（加盟商/门店视图的待办） */
    private Long pendingOrderCount;

    /** 总部：物料供货排行（金额降序前十） */
    private List<MaterialRankVO> materialRank;
    /** 总部：存在低于预警下限物料的门店清单 */
    private List<WarningStoreVO> warningStores;
    /** 加盟商/门店：预警物料清单 */
    private List<WarningMaterialVO> warningMaterials;

    @Data
    public static class MaterialRankVO {
        private Long materialId;
        private String materialName;
        private String spec;
        private String unit;
        private BigDecimal totalQty;
        private BigDecimal totalAmount;
    }

    @Data
    public static class WarningStoreVO {
        private Long storeId;
        private String storeCode;
        private String storeName;
        /** 低于预警下限的物料种数 */
        private Long warningCount;
        /** 预警物料名称，顿号分隔 */
        private String materialNames;
    }

    @Data
    public static class WarningMaterialVO {
        private String storeCode;
        private String storeName;
        private String materialName;
        private String spec;
        private String unit;
        private BigDecimal currentQty;
        private BigDecimal warnMinQty;
    }

    @Data
    public static class StoreStatVO {
        private String storeType;
        private Long totalCount;
        private Long activeCount;
        private Long inactiveCount;
    }

    @Data
    public static class FranchiseeStatusVO {
        private String status;
        private Long totalCount;
    }

    @Data
    public static class SupplyPeriodVO {
        private Long orderCount;
        private BigDecimal totalAmount;
    }
}
