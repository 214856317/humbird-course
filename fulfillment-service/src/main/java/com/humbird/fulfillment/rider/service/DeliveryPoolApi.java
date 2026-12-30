package com.humbird.fulfillment.rider.service;

/**
 * 配送抢单池契约（骑手域对外）。
 * 商家出餐要"把配送单落进抢单池"——池表 delivery_order 是骑手域的表，
 * 商家域从这里投递，不许摸 DeliveryOrderMapper。
 * 数据 owner 是骑手域，接口立在骑手域；拆分后本接口升格为 rider-service 的内部 API。
 */
public interface DeliveryPoolApi {

    /**
     * 出餐落池：创建一条待接单配送单（取餐地址 = 门店地址，收货地址 = 下单时的收货快照）。
     * uk_order 唯一键保证一单一条池记录，重复落池按幂等吸收（内部处理，调用方无需捕获）。
     */
    void dropIntoPool(Long orderId, String pickupAddress, String receiveAddress);
}
