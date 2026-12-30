package com.humbird.single.merchant.service;

import com.humbird.single.merchant.dto.SkuBrief;
import com.humbird.single.merchant.entity.ProductSku;
import com.humbird.single.merchant.entity.ProductSpu;
import com.humbird.single.merchant.enums.ProductStatus;
import com.humbird.single.merchant.mapper.ProductSkuMapper;
import com.humbird.single.merchant.mapper.ProductSpuMapper;
import org.springframework.stereotype.Service;

/**
 * ProductQueryApi 的单体默认实现：包一层商家域自己的 Mapper，同进程直查。
 * 拆分后这个类换成对 merchant-service 内部 API 的远程调用，接口签名不变。
 */
@Service
public class ProductQueryApiImpl implements ProductQueryApi {

    private final ProductSkuMapper productSkuMapper;
    private final ProductSpuMapper productSpuMapper;

    public ProductQueryApiImpl(ProductSkuMapper productSkuMapper, ProductSpuMapper productSpuMapper) {
        this.productSkuMapper = productSkuMapper;
        this.productSpuMapper = productSpuMapper;
    }

    @Override
    public SkuBrief getOnShelfSku(Long skuId) {
        ProductSku sku = productSkuMapper.selectById(skuId);
        // 上架过滤是商家域的规则：不存在 / 已下架统一返回 null，调用方不认识 ProductStatus
        if (sku == null || sku.getStatus() != ProductStatus.ON_SHELF.getCode()) {
            return null;
        }
        return SkuBrief.from(sku, productSpuMapper.selectById(sku.getSpuId()));
    }
}
