package com.fangu.middle.member;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fangu.middle.common.BizException;
import com.fangu.middle.common.PageResult;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/** 卡项目录：总部统一维护，门店开卡只能选择启用中的卡项 */
@Service
@RequiredArgsConstructor
public class CardProductService {

    private final CardProductMapper productMapper;

    public PageResult<CardProduct> page(long pageNum, long pageSize, String keyword, String status) {
        return PageResult.of(productMapper.selectPage(
                new Page<>(pageNum, pageSize),
                Wrappers.<CardProduct>lambdaQuery()
                        .and(keyword != null && !keyword.isBlank(), w -> w
                                .like(CardProduct::getProductName, keyword)
                                .or()
                                .like(CardProduct::getProductCode, keyword))
                        .eq(status != null && !status.isBlank(), CardProduct::getStatus, status)
                        .orderByAsc(CardProduct::getId)));
    }

    public List<CardProduct> options() {
        return productMapper.selectList(Wrappers.<CardProduct>lambdaQuery()
                .eq(CardProduct::getStatus, "ENABLED")
                .orderByAsc(CardProduct::getId));
    }

    public CardProduct requireEnabled(Long id) {
        CardProduct product = productMapper.selectById(id);
        if (product == null) {
            throw new BizException(40001, "卡项不存在");
        }
        if (!"ENABLED".equals(product.getStatus())) {
            throw new BizException(40004, "卡项已停用，不能开卡");
        }
        return product;
    }

    @Transactional
    public Long create(CardProductReq req) {
        validate(req);
        CardProduct product = new CardProduct();
        product.setProductCode("CPT" + System.nanoTime() % 1_000_000_000L);
        apply(product, req);
        product.setStatus("ENABLED");
        productMapper.insert(product);
        product.setProductCode(String.format("CP%04d", product.getId()));
        productMapper.updateById(product);
        return product.getId();
    }

    @Transactional
    public void update(Long id, CardProductReq req) {
        CardProduct product = productMapper.selectById(id);
        if (product == null) {
            throw new BizException(40001, "卡项不存在");
        }
        validate(req);
        apply(product, req);
        productMapper.updateById(product);
    }

    public void changeStatus(Long id, boolean enabled) {
        CardProduct product = productMapper.selectById(id);
        if (product == null) {
            throw new BizException(40001, "卡项不存在");
        }
        product.setStatus(enabled ? "ENABLED" : "DISABLED");
        productMapper.updateById(product);
    }

    private void apply(CardProduct product, CardProductReq req) {
        product.setProductName(req.getProductName().trim());
        product.setCardType(req.getCardType());
        product.setFacePrice(req.getFacePrice());
        product.setBaseAmount("SAVED_VALUE".equals(req.getCardType()) ? req.getBaseAmount() : BigDecimal.ZERO);
        product.setGiftAmount("SAVED_VALUE".equals(req.getCardType()) ? req.getGiftAmount() : BigDecimal.ZERO);
        product.setTotalTimes("TIMES".equals(req.getCardType()) ? req.getTotalTimes() : 0);
        product.setGiftTimes("TIMES".equals(req.getCardType()) ? req.getGiftTimes() : 0);
        product.setValidMonths(req.getValidMonths());
        product.setCommissionRate(req.getCommissionRate());
        product.setServiceCommissionRate(req.getServiceCommissionRate());
        product.setRemark(req.getRemark());
    }

    private void validate(CardProductReq req) {
        if (req.getProductName() == null || req.getProductName().isBlank()) {
            throw new BizException(40001, "请填写卡项名称");
        }
        if (!"TIMES".equals(req.getCardType()) && !"SAVED_VALUE".equals(req.getCardType())) {
            throw new BizException(40001, "卡类型取值为 TIMES 次卡或 SAVED_VALUE 储值卡");
        }
        if (req.getFacePrice() == null || req.getFacePrice().compareTo(BigDecimal.ZERO) < 0) {
            throw new BizException(40001, "请填写正确的售价");
        }
        if ("TIMES".equals(req.getCardType())) {
            if (req.getTotalTimes() == null || req.getTotalTimes() <= 0) {
                throw new BizException(40001, "次卡购买次数需大于 0");
            }
            if (req.getGiftTimes() == null || req.getGiftTimes() < 0) {
                throw new BizException(40001, "赠送次数不能为负数");
            }
        }
        if ("SAVED_VALUE".equals(req.getCardType())) {
            if (req.getBaseAmount() == null || req.getBaseAmount().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BizException(40001, "储值本金需大于 0");
            }
            if (req.getGiftAmount() == null || req.getGiftAmount().compareTo(BigDecimal.ZERO) < 0) {
                throw new BizException(40001, "赠送金额不能为负数");
            }
        }
        if (req.getValidMonths() == null || req.getValidMonths() <= 0) {
            throw new BizException(40001, "有效期需大于 0 个月");
        }
        checkRate(req.getCommissionRate(), "开卡提成比例");
        checkRate(req.getServiceCommissionRate(), "耗卡提成比例");
    }

    private void checkRate(BigDecimal rate, String label) {
        if (rate == null || rate.compareTo(BigDecimal.ZERO) < 0 || rate.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new BizException(40001, label + "需在 0~100 之间");
        }
    }

    @Data
    public static class CardProductReq {
        private String productName;
        /** TIMES / SAVED_VALUE */
        private String cardType;
        private BigDecimal facePrice;
        private BigDecimal baseAmount;
        private BigDecimal giftAmount;
        private Integer totalTimes;
        private Integer giftTimes;
        private Integer validMonths;
        private BigDecimal commissionRate;
        private BigDecimal serviceCommissionRate;
        private String remark;
    }
}
