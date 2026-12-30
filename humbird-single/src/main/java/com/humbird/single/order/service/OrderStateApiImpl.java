package com.humbird.single.order.service;

import com.humbird.common.api.OrderStateApi;
import org.springframework.stereotype.Service;

/**
 * OrderStateApi 的单体默认实现：透传给 OrderFlowService（ADR-05 的唯一状态机入口）。
 * 拆分后换成对 order-service 内部 API 的远程调用，调用方一行不改。
 */
@Service
public class OrderStateApiImpl implements OrderStateApi {

    private final OrderFlowService orderFlowService;

    public OrderStateApiImpl(OrderFlowService orderFlowService) {
        this.orderFlowService = orderFlowService;
    }

    @Override
    public void transition(Long orderId, int toStatus, int operatorType, Long operatorId, String remark) {
        orderFlowService.transition(orderId, toStatus, operatorType, operatorId, remark);
    }

    @Override
    public boolean transitionIfStatus(Long orderId, int fromStatus, int toStatus, int operatorType, Long operatorId, String remark) {
        return orderFlowService.transitionIfStatus(orderId, fromStatus, toStatus, operatorType, operatorId, remark);
    }

    @Override
    public void markPaid(Long orderId, java.time.LocalDateTime payTime) {
        orderFlowService.markPaid(orderId, payTime);
    }
}
