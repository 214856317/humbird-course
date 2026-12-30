package com.humbird.single.merchant.dto;

import com.humbird.single.merchant.entity.ProductSku;
import com.humbird.single.merchant.entity.ProductSpu;

/**
 * SKU 简报：ProductQueryApi 的返回契约。
 * 下单要用的字段全在这里（归属店 / 名称 / 单价），spu_name 一并给出省一次查询——
 * 商品表的其余字段不出商家域，契约越窄，将来换远程调用传输的越少，边界越稳。
 */
public class SkuBrief {

    private Long skuId;
    private Long spuId;
    private Long merchantId;
    private String skuName;
    private String spuName;
    private Long price;

    public SkuBrief() {
    }

    public static SkuBrief from(ProductSku sku, ProductSpu spu) {
        SkuBrief b = new SkuBrief();
        b.skuId = sku.getId();
        b.spuId = sku.getSpuId();
        b.merchantId = sku.getMerchantId();
        b.skuName = sku.getName();
        b.spuName = spu == null ? "" : spu.getName();
        b.price = sku.getPrice();
        return b;
    }

    public Long getSkuId() {
        return skuId;
    }

    public Long getSpuId() {
        return spuId;
    }

    public Long getMerchantId() {
        return merchantId;
    }

    public String getSkuName() {
        return skuName;
    }

    public String getSpuName() {
        return spuName;
    }

    public Long getPrice() {
        return price;
    }
}
