package com.humbird.single.ws;

import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * OrderNotifyApi 的单体默认实现：透传给 ws 域的 OrderPushService（推送 owner）。
 * 拆分后换成消息事件实现，接口签名不变。
 */
@Service
public class OrderNotifyApiImpl implements OrderNotifyApi {

    private final OrderPushService orderPushService;

    public OrderNotifyApiImpl(OrderPushService orderPushService) {
        this.orderPushService = orderPushService;
    }

    @Override
    public void notifyNewOrder(Long merchantUserId, Long orderId, String orderNo, Long payAmount) {
        orderPushService.pushAfterCommit(merchantUserId, Map.of(
                "event", "NEW_ORDER",
                "orderId", orderId,
                "orderNo", orderNo,
                "payAmount", payAmount
        ));
    }
}
