package com.humbird.single.order.service;

import com.humbird.single.order.dto.OrderSnapshot;
import com.humbird.single.order.mapper.OrderMapper;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * OrderQueryApi 的单体默认实现：包一层 OrderMapper，同进程直查。
 * 拆分后这个类换成远程调用实现（走注册中心按服务名寻址），接口签名不变——契约先行买到的就是这层保险。
 */
@Service
public class OrderQueryApiImpl implements OrderQueryApi {

    private final OrderMapper orderMapper;

    public OrderQueryApiImpl(OrderMapper orderMapper) {
        this.orderMapper = orderMapper;
    }

    @Override
    public OrderSnapshot getOrder(Long orderId) {
        return OrderSnapshot.from(orderMapper.selectById(orderId));
    }

    @Override
    public List<OrderSnapshot> getOrders(List<Long> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) {
            return List.of();
        }
        return orderMapper.selectBatchIds(orderIds).stream().map(OrderSnapshot::from).toList();
    }
}
