package com.fangu.middle.stock;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface StockQueryMapper {

    /** 门店库存台账：主表 store_stock，数据权限拦截器按 store_id 追加归属条件 */
    @Select("<script>"
            + "SELECT ss.store_id AS storeId, s.store_code AS storeCode, s.name AS storeName, "
            + "ss.material_id AS materialId, m.code AS materialCode, m.name AS materialName, "
            + "m.spec AS spec, m.unit AS unit, ss.current_qty AS currentQty, "
            + "m.warn_min_qty AS warnMinQty, ss.updated_at AS updatedAt "
            + "FROM store_stock ss "
            + "LEFT JOIN store s ON s.id = ss.store_id "
            + "LEFT JOIN material m ON m.id = ss.material_id "
            + "WHERE 1 = 1 "
            + "<if test='q.storeId != null'>AND ss.store_id = #{q.storeId} </if>"
            + "<if test='q.storeName != null and q.storeName != \"\"'>AND s.name LIKE CONCAT('%', #{q.storeName}, '%') </if>"
            + "<if test='q.materialName != null and q.materialName != \"\"'>AND m.name LIKE CONCAT('%', #{q.materialName}, '%') </if>"
            + "ORDER BY ss.updated_at DESC, ss.id DESC"
            + "</script>")
    IPage<StockVO> selectStockPage(IPage<StockVO> page, @Param("q") StockController.StockQuery q);

    /**
     * 出入库流水：主表 stock_flow，数据权限拦截器按 store_id 追加归属条件。
     * 采购单/核销单号用标量子查询取值，避免 JOIN 引入同名列干扰权限条件。
     */
    @Select("<script>"
            + "SELECT f.id, f.store_id AS storeId, s.name AS storeName, "
            + "f.material_id AS materialId, m.name AS materialName, m.spec AS spec, m.unit AS unit, "
            + "f.flow_type AS flowType, f.qty AS qty, f.request_no AS requestNo, "
            + "CASE f.flow_type "
            + "  WHEN 'SALE_IN' THEN (SELECT o.order_no FROM sale_order o WHERE o.id = f.relate_order_id) "
            + "  WHEN 'WRITE_OFF' THEN (SELECT w.writeoff_no FROM store_writeoff w WHERE w.id = f.relate_order_id) "
            + "END AS relateNo, "
            + "f.created_at AS createdAt "
            + "FROM stock_flow f "
            + "LEFT JOIN store s ON s.id = f.store_id "
            + "LEFT JOIN material m ON m.id = f.material_id "
            + "WHERE 1 = 1 "
            + "<if test='q.storeId != null'>AND f.store_id = #{q.storeId} </if>"
            + "<if test='q.flowType != null and q.flowType != \"\"'>AND f.flow_type = #{q.flowType} </if>"
            + "<if test='q.materialName != null and q.materialName != \"\"'>"
            + "AND m.name LIKE CONCAT('%', #{q.materialName}, '%') </if>"
            + "ORDER BY f.id DESC"
            + "</script>")
    IPage<StockFlowVO> selectFlowPage(IPage<StockFlowVO> page, @Param("q") StockController.FlowQuery q);
}
