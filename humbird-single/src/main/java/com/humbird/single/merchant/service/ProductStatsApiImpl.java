package com.humbird.single.merchant.service;

import com.humbird.single.merchant.mapper.ProductSkuMapper;
import org.springframework.stereotype.Service;

/**
 * ProductStatsApi 默认实现：进程内直调 ProductSkuMapper 更新 product_sku.sales。
 * 拆分时整体替换为销量事件消费者实现，签名即契约，调用方（order 域）不动。
 */
@Service
public class ProductStatsApiImpl implements ProductStatsApi {

    private final ProductSkuMapper productSkuMapper;

    public ProductStatsApiImpl(ProductSkuMapper productSkuMapper) {
        this.productSkuMapper = productSkuMapper;
    }

    @Override
    public void addSales(Long skuId, Integer qty) {
        productSkuMapper.increaseSales(skuId, qty);
    }

    @Override
    public void subtractSales(Long skuId, Integer qty) {
        productSkuMapper.decreaseSales(skuId, qty);
    }
}
