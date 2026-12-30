package com.humbird.common.api;

/**
 * 落池契约：商家域出餐时把配送单送进骑手域的抢单池。
 * 数据 owner 是骑手域（delivery_order 表归 fulfillment），接口立在骑手域。
 * 幂等约定：uk_order 唯一键，重复落池（重复出餐/并发）由骑手域按幂等吸收，不报错。
 */
public interface DeliveryApi {

    /** 出餐落池：pickupAddress=门店地址（取餐），receiveAddress=下单收货快照 */
    void createPoolRecord(Long orderId, String pickupAddress, String receiveAddress);
}
