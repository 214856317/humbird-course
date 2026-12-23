package com.humbird.single.order.mq;

import lombok.Data;

@Data
public class OrderCloseMessage {

    private Long orderId;

    private String orderNo;

    public static OrderCloseMessage of(Long orderId, String orderNo) {
        OrderCloseMessage orderCloseMessage = new OrderCloseMessage();
        orderCloseMessage.setOrderId(orderId);
        orderCloseMessage.setOrderNo(orderNo);
        return orderCloseMessage;
    }

}
