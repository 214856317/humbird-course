package com.humbird.single.order.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.humbird.single.order.dto.OrderItemSnapshot;
import com.humbird.single.order.dto.OrderSnapshot;
import com.humbird.single.order.entity.OrderItem;
import com.humbird.single.order.entity.Orders;
import com.humbird.single.order.mapper.OrderItemMapper;
import com.humbird.single.order.mapper.OrderMapper;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * OrderQueryApi 的单体默认实现：包一层订单域自己的 Mapper，同进程直查。
 * 拆分后这个类换成对 order-service 内部 API 的远程调用，接口签名不变。
 */
@Service
public class OrderQueryApiImpl implements OrderQueryApi {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;

    public OrderQueryApiImpl(OrderMapper orderMapper, OrderItemMapper orderItemMapper) {
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
    }

    @Override
    public OrderSnapshot getOrder(Long orderId) {
        return OrderSnapshot.from(orderMapper.selectById(orderId));
    }

    @Override
    public OrderSnapshot getByOrderNo(String orderNo) {
        if (orderNo == null || orderNo.isBlank()) {
            return null;
        }
        return OrderSnapshot.from(orderMapper.selectOne(Wrappers.<Orders>lambdaQuery()
                .eq(Orders::getOrderNo, orderNo)
                .last("LIMIT 1")));
    }

    @Override
    public List<OrderSnapshot> getOrders(List<Long> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) {
            return List.of();
        }
        return orderMapper.selectBatchIds(orderIds).stream().map(OrderSnapshot::from).toList();
    }

    @Override
    public List<OrderItemSnapshot> getItems(Long orderId) {
        return orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery()
                        .eq(OrderItem::getOrderId, orderId))
                .stream().map(OrderItemSnapshot::from).toList();
    }

    @Override
    public List<OrderSnapshot> listByMerchant(Long merchantId, Integer status) {
        return orderMapper.selectList(Wrappers.<Orders>lambdaQuery()
                        .eq(Orders::getMerchantId, merchantId)
                        .eq(status != null, Orders::getStatus, status)
                        .orderByDesc(Orders::getId))
                .stream().map(OrderSnapshot::from).toList();
    }

    @Override
    public Map<Integer, Long> countByStatusForMerchant(Long merchantId) {
        Map<Integer, Long> byStatus = new LinkedHashMap<>();
        for (Orders o : orderMapper.selectList(Wrappers.<Orders>lambdaQuery()
                .eq(Orders::getMerchantId, merchantId))) {
            byStatus.merge(o.getStatus(), 1L, Long::sum);
        }
        return byStatus;
    }
}
