package com.fangu.middle.report;

import com.fangu.middle.auth.AuthService;
import com.fangu.middle.auth.CurrentAccount;
import com.fangu.middle.common.BizException;
import com.fangu.middle.common.R;
import com.fangu.middle.datascope.DataScope;
import com.fangu.middle.report.ReconciliationVO.DetailVO;
import com.fangu.middle.report.ReconciliationVO.FranchiseeSummaryVO;
import com.fangu.middle.report.ReconciliationVO.MaterialSummaryVO;
import com.fangu.middle.report.ReconciliationVO.StoreSummaryVO;
import com.fangu.middle.report.SupplyDashboardVO.FranchiseeStatusVO;
import com.fangu.middle.report.SupplyDashboardVO.StoreStatVO;
import com.fangu.middle.report.SupplyDashboardVO.SupplyPeriodVO;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 报表：供货对账（三维汇总 + Excel 导出）、核销数据大盘 */
@RestController
@RequestMapping("/report")
@RequiredArgsConstructor
public class ReportController {

    private final ReportQueryMapper reportQueryMapper;
    private final AuthService authService;

    /**
     * 供货对账：加盟商/门店/物料三个口径，仅统计已确认销货单。
     * 与导出口径完全一致，三个口径由同一批单据汇总。
     */
    @DataScope
    @GetMapping("/reconciliation")
    public R<ReconciliationVO> reconciliation(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        LocalDate[] range = resolveRange(startDate, endDate);
        return R.ok(buildReconciliation(range[0], range[1]));
    }

    /** 对账明细 Excel 导出：汇总页 + 明细页 */
    @DataScope
    @GetMapping("/reconciliation/export")
    public void exportReconciliation(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            HttpServletResponse response) throws IOException {
        LocalDate[] range = resolveRange(startDate, endDate);
        ReconciliationVO vo = buildReconciliation(range[0], range[1]);
        List<DetailVO> details = reportQueryMapper.reconciliationDetails(range[0], range[1]);

        List<SimpleXlsxWriter.Sheet> sheets = List.of(
                new SimpleXlsxWriter.Sheet("汇总", summaryRows(vo, range[0], range[1])),
                new SimpleXlsxWriter.Sheet("明细", detailRows(details)));
        byte[] bytes = SimpleXlsxWriter.write(sheets);

        String fileName = "供货对账_" + LocalDate.now().toString().replace("-", "") + ".xlsx";
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + encoded);
        response.setContentLength(bytes.length);
        response.getOutputStream().write(bytes);
        response.flushBuffer();
    }

    /**
     * 供货大盘（需求文档 4.9）：总部视图聚焦全局扩张与供货，加盟商视图聚焦自身门店进货与待办。
     * 同一套统计逻辑按 @DataScope 数据范围自动裁剪。
     */
    @DataScope
    @GetMapping("/supply-dashboard")
    public R<SupplyDashboardVO> supplyDashboard(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        LocalDate[] range = resolveRange(startDate, endDate);
        CurrentAccount acc = authService.current();
        boolean hq = "ALL".equals(acc.getDataScope());
        boolean storeScope = "STORE".equals(acc.getDataScope());

        SupplyDashboardVO vo = new SupplyDashboardVO();
        vo.setViewType(hq ? "HQ" : (storeScope ? "STORE" : "FRANCHISEE"));

        long join = 0;
        long direct = 0;
        long active = 0;
        long inactive = 0;
        for (StoreStatVO s : reportQueryMapper.storeStats()) {
            long total = nvl(s.getTotalCount());
            if ("DIRECT".equals(s.getStoreType())) {
                direct += total;
            } else if ("JOIN".equals(s.getStoreType())) {
                join += total;
            }
            active += nvl(s.getActiveCount());
            inactive += nvl(s.getInactiveCount());
        }
        vo.setStoreJoin(join);
        vo.setStoreDirect(direct);
        vo.setStoreActive(active);
        vo.setStoreInactive(inactive);

        SupplyPeriodVO period = reportQueryMapper.supplyPeriodStats(range[0], range[1]);
        vo.setOrderCount(period == null ? 0L : nvl(period.getOrderCount()));
        vo.setTotalAmount(period == null || period.getTotalAmount() == null
                ? BigDecimal.ZERO : period.getTotalAmount());

        if (hq) {
            long normal = 0;
            long frozen = 0;
            for (FranchiseeStatusVO f : reportQueryMapper.franchiseeStatusStats()) {
                if ("NORMAL".equals(f.getStatus())) {
                    normal += nvl(f.getTotalCount());
                } else if ("FROZEN".equals(f.getStatus())) {
                    frozen += nvl(f.getTotalCount());
                }
            }
            vo.setFranchiseeNormal(normal);
            vo.setFranchiseeFrozen(frozen);
            vo.setMaterialRank(reportQueryMapper.supplyMaterialRank(range[0], range[1]));
            vo.setWarningStores(reportQueryMapper.warningStores());
        } else {
            vo.setPendingOrderCount(reportQueryMapper.countPendingOrders());
            vo.setWarningMaterials(storeScope
                    ? reportQueryMapper.storeWarningMaterials()
                    : reportQueryMapper.franchiseeWarningMaterials());
        }
        return R.ok(vo);
    }

    private static long nvl(Long value) {
        return value == null ? 0L : value;
    }

    private ReconciliationVO buildReconciliation(LocalDate start, LocalDate end) {
        List<FranchiseeSummaryVO> franchisees = reportQueryMapper.sumByFranchisee(start, end);
        List<StoreSummaryVO> stores = reportQueryMapper.sumByStore(start, end);
        List<MaterialSummaryVO> materials = reportQueryMapper.sumByMaterial(start, end);

        ReconciliationVO vo = new ReconciliationVO();
        vo.setFranchisees(franchisees);
        vo.setStores(stores);
        vo.setMaterials(materials);
        vo.setFranchiseeCount((long) franchisees.size());
        vo.setStoreCount((long) stores.size());
        vo.setOrderCount(franchisees.stream()
                .map(FranchiseeSummaryVO::getOrderCount)
                .filter(java.util.Objects::nonNull)
                .mapToLong(Long::longValue)
                .sum());
        vo.setTotalAmount(franchisees.stream()
                .map(FranchiseeSummaryVO::getTotalAmount)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        return vo;
    }

    /** 汇总页：统计区间 + 总览 + 三个口径明细表 */
    private List<List<Object>> summaryRows(ReconciliationVO vo, LocalDate start, LocalDate end) {
        List<List<Object>> rows = new ArrayList<>();
        rows.add(List.of("供货对账汇总"));
        rows.add(List.of("统计区间", start + " 至 " + end));
        rows.add(List.of("统计口径", "仅统计已确认销货单，未确认与已取消单据不计入"));
        rows.add(List.of("单据数量", vo.getOrderCount()));
        rows.add(List.of("门店数量", vo.getStoreCount()));
        rows.add(List.of("加盟商数量", vo.getFranchiseeCount()));
        rows.add(List.of("供货总金额", money(vo.getTotalAmount())));
        rows.add(List.of());

        rows.add(List.of("按加盟商汇总"));
        rows.add(List.of("加盟商编码", "加盟商名称", "单据数量", "供货金额"));
        for (FranchiseeSummaryVO f : vo.getFranchisees()) {
            rows.add(List.of(nullToEmpty(f.getFranchiseeCode()), nullToEmpty(f.getFranchiseeName()),
                    f.getOrderCount(), money(f.getTotalAmount())));
        }
        rows.add(List.of());

        rows.add(List.of("按门店汇总"));
        rows.add(List.of("门店编码", "门店名称", "所属加盟商", "单据数量", "供货金额"));
        for (StoreSummaryVO s : vo.getStores()) {
            rows.add(List.of(nullToEmpty(s.getStoreCode()), nullToEmpty(s.getStoreName()),
                    nullToEmpty(s.getFranchiseeName()), s.getOrderCount(), money(s.getTotalAmount())));
        }
        rows.add(List.of());

        rows.add(List.of("按物料汇总"));
        rows.add(List.of("物料名称", "规格", "单位", "供货数量", "供货金额"));
        for (MaterialSummaryVO m : vo.getMaterials()) {
            rows.add(List.of(nullToEmpty(m.getMaterialName()), nullToEmpty(m.getSpec()),
                    nullToEmpty(m.getUnit()), m.getTotalQty(), money(m.getTotalAmount())));
        }
        return rows;
    }

    /** 明细页：单据号、门店、物料、数量、单价、金额、确认日期 */
    private List<List<Object>> detailRows(List<DetailVO> details) {
        List<List<Object>> rows = new ArrayList<>();
        rows.add(List.of("单据号", "单据日期", "门店", "加盟商", "物料", "规格", "单位",
                "数量", "单价", "金额", "确认日期"));
        for (DetailVO d : details) {
            rows.add(List.of(nullToEmpty(d.getOrderNo()), nullToEmpty(d.getOrderDate()),
                    nullToEmpty(d.getStoreName()), nullToEmpty(d.getFranchiseeName()),
                    nullToEmpty(d.getMaterialName()), nullToEmpty(d.getSpec()), nullToEmpty(d.getUnit()),
                    d.getQty(), money(d.getPrice()), money(d.getAmount()), nullToEmpty(d.getConfirmedAt())));
        }
        return rows;
    }

    private BigDecimal money(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private LocalDate[] resolveRange(LocalDate startDate, LocalDate endDate) {
        LocalDate today = LocalDate.now();
        LocalDate start = startDate == null ? today.withDayOfMonth(1) : startDate;
        LocalDate end = endDate == null ? today : endDate;
        if (end.isBefore(start)) {
            throw new BizException(40001, "结束日期不能早于开始日期");
        }
        return new LocalDate[]{start, end};
    }

    /**
     * range: today / week / month / year / custom（自定义须传 startDate、endDate）
     */
    @DataScope
    @GetMapping("/writeoff-dashboard")
    public R<DashboardVO> writeoffDashboard(
            @RequestParam(defaultValue = "today") String range,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        LocalDate today = LocalDate.now();
        LocalDate start;
        LocalDate endExclusive;
        switch (range) {
            case "week" -> {
                start = today.with(DayOfWeek.MONDAY);
                endExclusive = today.plusDays(1);
            }
            case "month" -> {
                start = today.withDayOfMonth(1);
                endExclusive = today.plusDays(1);
            }
            case "year" -> {
                start = today.withDayOfYear(1);
                endExclusive = today.plusDays(1);
            }
            case "custom" -> {
                if (startDate == null || endDate == null) {
                    throw new BizException(40001, "请选择开始与结束日期");
                }
                start = startDate;
                endExclusive = endDate.plusDays(1);
            }
            default -> {
                start = today;
                endExclusive = today.plusDays(1);
            }
        }
        if (!endExclusive.isAfter(start)) {
            throw new BizException(40001, "结束日期不能早于开始日期");
        }
        LocalDateTime from = start.atStartOfDay();
        LocalDateTime to = endExclusive.atStartOfDay();

        DashboardVO vo = new DashboardVO();
        vo.setTotalWriteoffs(reportQueryMapper.countWriteoffs(from, to));
        vo.setTotalRevenue(reportQueryMapper.sumRevenue(from, to));
        vo.setTotalQty(reportQueryMapper.sumQty(from, to));
        vo.setPackages(reportQueryMapper.packageRank(from, to));
        vo.setProducts(reportQueryMapper.productRank(from, to));
        vo.setBeauticians(reportQueryMapper.beauticianRank(from, to));
        return R.ok(vo);
    }
}
