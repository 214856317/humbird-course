package com.humbird.single.order.service;

/**
 * 库存契约（订单域对外，ADR-06）。
 * 立在订单域的原因：库存是订单域的表，商家域只是"读可售数、建 SKU 时初始化、退款时释放"。
 * 拆分后本接口的实现换成 order-service 的远程调用（WebClient/OpenFeign），调用方一行不改。
 */
public interface InventoryApi {

    /** 建 SKU 时初始化库存行（商家域建 SKU 后调用；sku_id 唯一键，重复建按幂等吸收） */
    void create(Long skuId, Integer stock);

    /** 可售数（stock - locked_stock）；前台浏览与商家管理端展示口径 */
    int getAvailable(Long skuId);

    /** 释放预扣库存（商家域退款审核通过后调用；订单域内部直接用 InventoryMapper，不走契约） */
    void release(Long skuId, Integer qty);
}
