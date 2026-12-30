package com.humbird.single.merchant.service;

import com.humbird.single.merchant.dto.SkuBrief;

/**
 * 商品只读查询契约（商家域对外）。
 * 其他域要"看一眼商品"（典型：订单域下单查价），从这里拿简报，不许摸 ProductSkuMapper。
 * 数据 owner 是商家域，接口立在商家域；拆分后本接口升格为 merchant-service 的内部 API（internal/**）。
 */
public interface ProductQueryApi {

    /**
     * 查"可售 SKU"简报：存在且上架才返回，否则返回 null（含 SKU 不存在、已下架）。
     * 上架过滤是商家域的业务规则，收在 owner 侧——调用方只判断 null，不认识 ProductStatus。
     */
    SkuBrief getOnShelfSku(Long skuId);
}
