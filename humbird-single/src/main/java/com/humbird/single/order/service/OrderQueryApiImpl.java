package com.humbird.single.order.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.humbird.common.api.OrderQueryApi;
import com.humbird.common.api.dto.OrderItemSnapshot;
import com.humbird.common.api.dto.OrderSnapshot;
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
 * from(entity) 工厂留在实现类里——common 的契约 DTO 不许 import 单体的实体。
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
        return toSnapshot(orderMapper.selectById(orderId));
    }

    @Override
    public OrderSnapshot getByOrderNo(String orderNo) {
        if (orderNo == null || orderNo.isBlank()) {
            return null;
        }
        return toSnapshot(orderMapper.selectOne(Wrappers.<Orders>lambdaQuery()
                .eq(Orders::getOrderNo, orderNo)
                .last("LIMIT 1")));
    }

    @Override
    public List<OrderSnapshot> getOrders(List<Long> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) {
            return List.of();
        }
        return orderMapper.selectBatchIds(orderIds).stream().map(this::toSnapshot).toList();
    }

    @Override
    public List<OrderItemSnapshot> getItems(Long orderId) {
        return orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery()
                        .eq(OrderItem::getOrderId, orderId))
                .stream().map(this::toItemSnapshot).toList();
    }

    @Override
    public List<OrderSnapshot> listByMerchant(Long merchantId, Integer status) {
        return orderMapper.selectList(Wrappers.<Orders>lambdaQuery()
                        .eq(Orders::getMerchantId, merchantId)
                        .eq(status != null, Orders::getStatus, status)
                        .orderByDesc(Orders::getId))
                .stream().map(this::toSnapshot).toList();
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

    /** 实体 → 契约快照：字段搬运只准发生在订单域自己的实现类里 */
    private OrderSnapshot toSnapshot(Orders o) {
        if (o == null) {
            return null;
        }
        OrderSnapshot s = new OrderSnapshot();
        s.setId(o.getId());
        s.setOrderNo(o.getOrderNo());
        s.setStatus(o.getStatus());
        s.setUserId(o.getUserId());
        s.setMerchantId(o.getMerchantId());
        s.setAddressSnapshot(o.getAddressSnapshot());
        s.setPayAmount(o.getPayAmount());
        s.setCreateTime(o.getCreateTime());
        return s;
    }

    private OrderItemSnapshot toItemSnapshot(OrderItem i) {
        if (i == null) {
            return null;
        }
        OrderItemSnapshot s = new OrderItemSnapshot();
        s.setSkuId(i.getSkuId());
        s.setSpuName(i.getSpuName());
        s.setSkuName(i.getSkuName());
        s.setPrice(i.getPrice());
        s.setQuantity(i.getQuantity());
        return s;
    }
}
