package com.humbird.single.order.service;

public interface OrderStateApi {

    boolean transitionIfStatus(Long orderId, int from, int to, Long operatorId, String remark);

}
