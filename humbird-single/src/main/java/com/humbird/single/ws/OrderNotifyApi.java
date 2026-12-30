package com.humbird.single.ws;

import java.util.Map;

/**
 * 订单事件通知契约（ws 域对外，粘连点 3 的解法）。
 * "支付只负责把钱的事说出去，谁要听谁自己来拿"——支付域支付成功后调本契约喊一声，
 * 不再认识 OrderPushService（推送 owner 是 ws 域）。
 * 拆分后本接口的实现换成消息通知（order-service/pay-service 发事件，推送服务消费后推 WebSocket），
 * 调用方一行不改。
 */
public interface OrderNotifyApi {

    /**
     * 支付成功后通知商家侧（事务提交后才推，见实现）。
     * @param merchantUserId 商家绑定账号的 userId——由调用方先经 MerchantQueryApi 查出
     */
    void notifyNewOrder(Long merchantUserId, Long orderId, String orderNo, Long payAmount);
}
