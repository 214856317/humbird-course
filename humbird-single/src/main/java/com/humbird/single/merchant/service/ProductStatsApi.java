package com.humbird.single.merchant.service;

/**
 * 销量契约（商家域对外）。
 * sales 是 product_sku 的展示字段，唯一写入方必须是商家域（唯一写入方原则）。
 * 订单域在下单锁定 / 取消释放时调本契约增减销量——进程内同事务，行为与原来
 * "lockStock 顺带 sales+qty" 完全等价；拆分后本接口的实现换成销量事件消费者
 * （order-service 发销量事件、merchant-service 消费更新），调用方一行不改。
 */
public interface ProductStatsApi {

    /** 下单锁定库存时同步加销量（销量口径 = 有效下单量） */
    void addSales(Long skuId, Integer qty);

    /** 取消 / 关单 / 退款释放时同步减销量（"取消 = 这单没发生过"，对账自洽） */
    void subtractSales(Long skuId, Integer qty);
}
