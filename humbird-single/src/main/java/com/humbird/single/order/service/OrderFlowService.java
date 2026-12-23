package com.humbird.single.order.service;

import com.humbird.common.exception.BusinessException;
import com.humbird.common.result.ErrorCode;
import com.humbird.single.order.entity.OrderStateLog;
import com.humbird.single.order.entity.Orders;
import com.humbird.single.order.enums.OrderStatus;
import com.humbird.single.order.mapper.OrderMapper;
import com.humbird.single.order.mapper.OrderStateLogMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 订单状态流转收口（ADR-05）：全系统唯一允许改 orders.status 的地方。
 * 调用方只报"意图"（要流转成什么），从哪来、合不合法由状态机查表回答；
 * 校验 → 更新 → 写 order_state_log 三步在同一事务，不可拆。
 * operator_type 取值见 OperatorType 枚举（1 用户 / 2 商家 / 3 系统 / 4 骑手）——调用方传枚举，不裸写数字。
 */
@Service
public class OrderFlowService {

    private final OrderMapper orderMapper;
    private final OrderStateLogMapper stateLogMapper;

    public OrderFlowService(OrderMapper orderMapper, OrderStateLogMapper stateLogMapper) {
        this.orderMapper = orderMapper;
        this.stateLogMapper = stateLogMapper;
    }

    /**
     * 状态流转唯一入口：查当前状态 → 查合法流转表 → 更新 + 留痕。
     * 非法流转抛 4002（订单状态不允许该操作）；重复操作天然被挡（第二次进来状态已不匹配）。
     * @return 流转后的最新订单
     */
    @Transactional
    public Orders transition(Long orderId, int toStatus,
                             int operatorType, Long operatorId, String remark) {
        Orders order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(ErrorCode.ORDER_NOT_FOUND);
        }
        int from = order.getStatus();
        if (!OrderStatus.canTransitTo(from, toStatus)) {
            throw new BusinessException(ErrorCode.ORDER_STATE_ILLEGAL);
        }
        order.setStatus(toStatus);
        orderMapper.updateById(order);

        OrderStateLog log = new OrderStateLog();
        log.setOrderId(orderId);
        log.setFromStatus(from);
        log.setToStatus(toStatus);
        log.setOperatorType(operatorType);
        log.setOperatorId(operatorId == null ? 0L : operatorId);
        log.setRemark(remark);
        stateLogMapper.insert(log);
        return order;
    }

    /*
     * 原子条件流转： CAS 先行判断
     */
    @Transactional
    public boolean transitionIfStatus(Long orderId, int fromStatus, int toStatus, int operatorType, Long operatorId, String remark) {
        int rows = orderMapper.casStatus(orderId, fromStatus, toStatus);

        if(rows  ==0 ) {
            return false;
        }

        OrderStateLog log = new OrderStateLog();
        log.setOrderId(orderId);
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        log.setOperatorType(operatorType);
        log.setOperatorId(operatorId == null ? 0L : operatorId);
        log.setRemark(remark);
        stateLogMapper.insert(log);
        return true;
    }
}