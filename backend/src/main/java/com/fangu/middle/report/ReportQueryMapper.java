package com.fangu.middle.report;

import com.fangu.middle.report.DashboardVO.BeauticianRankVO;
import com.fangu.middle.report.DashboardVO.PackageRankVO;
import com.fangu.middle.report.DashboardVO.ProductRankVO;
import com.fangu.middle.report.ReconciliationVO.DetailVO;
import com.fangu.middle.report.ReconciliationVO.FranchiseeSummaryVO;
import com.fangu.middle.report.ReconciliationVO.MaterialSummaryVO;
import com.fangu.middle.report.ReconciliationVO.StoreSummaryVO;
import com.fangu.middle.report.SupplyDashboardVO.FranchiseeStatusVO;
import com.fangu.middle.report.SupplyDashboardVO.MaterialRankVO;
import com.fangu.middle.report.SupplyDashboardVO.StoreStatVO;
import com.fangu.middle.report.SupplyDashboardVO.SupplyPeriodVO;
import com.fangu.middle.report.SupplyDashboardVO.WarningMaterialVO;
import com.fangu.middle.report.SupplyDashboardVO.WarningStoreVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface ReportQueryMapper {

    @Select("SELECT COUNT(*) FROM store_writeoff "
            + "WHERE created_at >= #{start} AND created_at < #{end}")
    long countWriteoffs(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT COALESCE(SUM(package_price), 0) FROM store_writeoff "
            + "WHERE created_at >= #{start} AND created_at < #{end}")
    BigDecimal sumRevenue(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Select("SELECT COALESCE(SUM(qty), 0) FROM store_writeoff_item "
            + "WHERE created_at >= #{start} AND created_at < #{end}")
    BigDecimal sumQty(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /** 套餐核销排行 */
    @Select("SELECT package_name AS packageName, COUNT(*) AS writeoffCount, "
            + "COALESCE(SUM(package_price), 0) AS revenue FROM store_writeoff "
            + "WHERE created_at >= #{start} AND created_at < #{end} "
            + "GROUP BY package_name ORDER BY writeoffCount DESC, revenue DESC LIMIT 10")
    List<PackageRankVO> packageRank(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /** 产品核销排行（带商品图） */
    @Select("SELECT i.material_id AS materialId, m.name AS materialName, m.image_url AS imageUrl, "
            + "m.unit AS unit, SUM(i.qty) AS qty FROM store_writeoff_item i "
            + "LEFT JOIN material m ON m.id = i.material_id "
            + "WHERE i.created_at >= #{start} AND i.created_at < #{end} "
            + "GROUP BY i.material_id, m.name, m.image_url, m.unit "
            + "ORDER BY qty DESC LIMIT 10")
    List<ProductRankVO> productRank(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /** 美容师排行（按核销单数，业绩取套餐价格快照） */
    @Select("SELECT beautician, COUNT(*) AS writeoffCount, "
            + "COALESCE(SUM(package_price), 0) AS revenue FROM store_writeoff "
            + "WHERE created_at >= #{start} AND created_at < #{end} "
            + "AND beautician IS NOT NULL AND beautician <> '' "
            + "GROUP BY beautician ORDER BY writeoffCount DESC, revenue DESC LIMIT 10")
    List<BeauticianRankVO> beauticianRank(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /**
     * 对账口径一：按加盟商汇总应付供货金额。
     * 以 sale_order 为 FROM 表，数据权限拦截器会在此表上追加 store_id / franchisee_id_snapshot 条件。
     */
    @Select("SELECT o.franchisee_id_snapshot AS franchiseeId, f.franchisee_code AS franchiseeCode, "
            + "f.name AS franchiseeName, COUNT(DISTINCT o.id) AS orderCount, "
            + "COALESCE(SUM(o.total_amount), 0) AS totalAmount "
            + "FROM sale_order o LEFT JOIN franchisee f ON f.id = o.franchisee_id_snapshot "
            + "WHERE o.status IN ('CONFIRMED', 'SHIPPED', 'RECEIVED') AND o.order_date >= #{start} AND o.order_date <= #{end} "
            + "GROUP BY o.franchisee_id_snapshot, f.franchisee_code, f.name "
            + "ORDER BY totalAmount DESC")
    List<FranchiseeSummaryVO> sumByFranchisee(@Param("start") LocalDate start, @Param("end") LocalDate end);

    /** 对账口径二：按门店汇总进货金额 */
    @Select("SELECT o.store_id AS storeId, s.store_code AS storeCode, s.name AS storeName, "
            + "f.name AS franchiseeName, COUNT(DISTINCT o.id) AS orderCount, "
            + "COALESCE(SUM(o.total_amount), 0) AS totalAmount "
            + "FROM sale_order o LEFT JOIN store s ON s.id = o.store_id "
            + "LEFT JOIN franchisee f ON f.id = o.franchisee_id_snapshot "
            + "WHERE o.status IN ('CONFIRMED', 'SHIPPED', 'RECEIVED') AND o.order_date >= #{start} AND o.order_date <= #{end} "
            + "GROUP BY o.store_id, s.store_code, s.name, f.name "
            + "ORDER BY totalAmount DESC")
    List<StoreSummaryVO> sumByStore(@Param("start") LocalDate start, @Param("end") LocalDate end);

    /** 对账口径三：按物料汇总供货数量与金额 */
    @Select("SELECT i.material_id AS materialId, m.name AS materialName, m.spec AS spec, m.unit AS unit, "
            + "COALESCE(SUM(i.qty), 0) AS totalQty, COALESCE(SUM(i.amount), 0) AS totalAmount "
            + "FROM sale_order o JOIN sale_order_item i ON i.order_id = o.id "
            + "LEFT JOIN material m ON m.id = i.material_id "
            + "WHERE o.status IN ('CONFIRMED', 'SHIPPED', 'RECEIVED') AND o.order_date >= #{start} AND o.order_date <= #{end} "
            + "GROUP BY i.material_id, m.name, m.spec, m.unit "
            + "ORDER BY totalAmount DESC")
    List<MaterialSummaryVO> sumByMaterial(@Param("start") LocalDate start, @Param("end") LocalDate end);

    /** 导出明细页：逐条列出已确认单据的商品行 */
    @Select("SELECT o.order_no AS orderNo, DATE_FORMAT(o.order_date, '%Y-%m-%d') AS orderDate, "
            + "s.name AS storeName, f.name AS franchiseeName, m.name AS materialName, "
            + "m.spec AS spec, m.unit AS unit, i.qty AS qty, i.price AS price, i.amount AS amount, "
            + "DATE_FORMAT(o.confirmed_at, '%Y-%m-%d %H:%i') AS confirmedAt "
            + "FROM sale_order o JOIN sale_order_item i ON i.order_id = o.id "
            + "LEFT JOIN store s ON s.id = o.store_id "
            + "LEFT JOIN franchisee f ON f.id = o.franchisee_id_snapshot "
            + "LEFT JOIN material m ON m.id = i.material_id "
            + "WHERE o.status IN ('CONFIRMED', 'SHIPPED', 'RECEIVED') AND o.order_date >= #{start} AND o.order_date <= #{end} "
            + "ORDER BY o.order_no, i.id")
    List<DetailVO> reconciliationDetails(@Param("start") LocalDate start, @Param("end") LocalDate end);

    /* ==================== 供货大盘（需求文档 4.9） ==================== */

    /** 总部：加盟商数量按状态区分（仅总部范围调用） */
    @Select("SELECT status AS status, COUNT(*) AS totalCount FROM franchisee GROUP BY status")
    List<FranchiseeStatusVO> franchiseeStatusStats();

    /** 门店数量：分列直营/加盟，并统计启用与停用（数据权限自动裁剪） */
    @Select("SELECT store_type AS storeType, COUNT(*) AS totalCount, "
            + "COALESCE(SUM(CASE WHEN is_active = 1 THEN 1 ELSE 0 END), 0) AS activeCount, "
            + "COALESCE(SUM(CASE WHEN is_active = 0 THEN 1 ELSE 0 END), 0) AS inactiveCount "
            + "FROM store GROUP BY store_type")
    List<StoreStatVO> storeStats();

    /** 本期供货单数与金额：按单据日期统计已确认单据 */
    @Select("SELECT COUNT(*) AS orderCount, COALESCE(SUM(total_amount), 0) AS totalAmount "
            + "FROM sale_order WHERE status IN ('CONFIRMED', 'SHIPPED', 'RECEIVED') "
            + "AND order_date >= #{start} AND order_date <= #{end}")
    SupplyPeriodVO supplyPeriodStats(@Param("start") LocalDate start, @Param("end") LocalDate end);

    /** 待确认单据数：需要处理的待办数量 */
    @Select("SELECT COUNT(*) FROM sale_order WHERE status = 'PENDING'")
    long countPendingOrders();

    /** 总部：物料供货排行，按金额降序取前十 */
    @Select("SELECT i.material_id AS materialId, m.name AS materialName, m.spec AS spec, m.unit AS unit, "
            + "COALESCE(SUM(i.qty), 0) AS totalQty, COALESCE(SUM(i.amount), 0) AS totalAmount "
            + "FROM sale_order o JOIN sale_order_item i ON i.order_id = o.id "
            + "LEFT JOIN material m ON m.id = i.material_id "
            + "WHERE o.status IN ('CONFIRMED', 'SHIPPED', 'RECEIVED') "
            + "AND o.order_date >= #{start} AND o.order_date <= #{end} "
            + "GROUP BY i.material_id, m.name, m.spec, m.unit "
            + "ORDER BY totalAmount DESC LIMIT 10")
    List<MaterialRankVO> supplyMaterialRank(@Param("start") LocalDate start, @Param("end") LocalDate end);

    /** 总部：库存预警门店清单（存在低于预警下限物料的门店） */
    @Select("SELECT s.id AS storeId, s.store_code AS storeCode, s.name AS storeName, "
            + "COUNT(*) AS warningCount, "
            + "GROUP_CONCAT(m.name ORDER BY m.name SEPARATOR '、') AS materialNames "
            + "FROM store s JOIN store_stock st ON st.store_id = s.id "
            + "JOIN material m ON m.id = st.material_id "
            + "WHERE st.current_qty < m.warn_min_qty "
            + "GROUP BY s.id, s.store_code, s.name "
            + "ORDER BY warningCount DESC")
    List<WarningStoreVO> warningStores();

    /** 加盟商：名下门店预警物料清单（以 store 为 FROM 表，加盟商范围可裁剪） */
    @Select("SELECT s.store_code AS storeCode, s.name AS storeName, m.name AS materialName, "
            + "m.spec AS spec, m.unit AS unit, st.current_qty AS currentQty, m.warn_min_qty AS warnMinQty "
            + "FROM store s JOIN store_stock st ON st.store_id = s.id "
            + "JOIN material m ON m.id = st.material_id "
            + "WHERE st.current_qty < m.warn_min_qty "
            + "ORDER BY (m.warn_min_qty - st.current_qty) DESC")
    List<WarningMaterialVO> franchiseeWarningMaterials();

    /** 门店：本店预警物料清单（以 store_stock 为 FROM 表，门店范围可裁剪） */
    @Select("SELECT m.name AS materialName, m.spec AS spec, m.unit AS unit, "
            + "st.current_qty AS currentQty, m.warn_min_qty AS warnMinQty "
            + "FROM store_stock st JOIN material m ON m.id = st.material_id "
            + "WHERE st.current_qty < m.warn_min_qty "
            + "ORDER BY (m.warn_min_qty - st.current_qty) DESC")
    List<WarningMaterialVO> storeWarningMaterials();
}
