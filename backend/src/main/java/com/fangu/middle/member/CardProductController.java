package com.fangu.middle.member;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import com.fangu.middle.audit.Audit;
import com.fangu.middle.common.PageResult;
import com.fangu.middle.common.R;
import com.fangu.middle.member.CardProductService.CardProductReq;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 卡项目录：总部统一维护，门店只读用于开卡 */
@RestController
@RequestMapping("/card-product")
@RequiredArgsConstructor
public class CardProductController {

    private final CardProductService productService;

    @SaCheckRole(value = {"HQ_ADMIN", "HQ_OPS", "HQ_FIN"}, mode = SaMode.OR)
    @GetMapping("/page")
    public R<PageResult<CardProduct>> page(ProductQuery query) {
        return R.ok(productService.page(
                query.getPageNum(), query.getPageSize(), query.getKeyword(), query.getStatus()));
    }

    /** 开卡页卡项下拉：所有门店角色可读启用中的卡项 */
    @SaCheckRole(value = {"HQ_ADMIN", "HQ_OPS", "HQ_FIN", "FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @GetMapping("/options")
    public R<List<CardProduct>> options() {
        return R.ok(productService.options());
    }

    @SaCheckRole(value = {"HQ_ADMIN", "HQ_OPS"}, mode = SaMode.OR)
    @Audit(type = "CARD_PRODUCT_SAVE")
    @PostMapping
    public R<Long> create(@RequestBody CardProductReq req) {
        return R.ok(productService.create(req));
    }

    @SaCheckRole(value = {"HQ_ADMIN", "HQ_OPS"}, mode = SaMode.OR)
    @Audit(type = "CARD_PRODUCT_UPDATE")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable Long id, @RequestBody CardProductReq req) {
        productService.update(id, req);
        return R.ok(null);
    }

    @SaCheckRole(value = {"HQ_ADMIN", "HQ_OPS"}, mode = SaMode.OR)
    @Audit(type = "CARD_PRODUCT_STATUS_CHANGE")
    @PutMapping("/{id}/status")
    public R<Void> changeStatus(@PathVariable Long id, @RequestBody StatusReq req) {
        productService.changeStatus(id, req.isEnabled());
        return R.ok(null);
    }

    @Data
    public static class ProductQuery {
        private long pageNum = 1;
        private long pageSize = 10;
        private String keyword;
        private String status;
    }

    @Data
    public static class StatusReq {
        private boolean enabled;
    }
}
