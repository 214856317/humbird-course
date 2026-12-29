package com.humbird.single.order.service;

import com.humbird.common.exception.BusinessException;
import com.humbird.common.result.ErrorCode;
import com.humbird.single.merchant.service.ProductStatsApi;
import com.humbird.single.order.entity.OrderItem;
import com.humbird.single.order.entity.Orders;
import com.humbird.single.order.mapper.InventoryMapper;
import com.humbird.single.order.mapper.OrderItemMapper;
import com.humbird.single.order.mapper.OrderMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderCoreService {

    private final InventoryMapper inventoryMapper;

    private final ProductStatsApi productStatsApi;

    private final OrderMapper orderMapper;

    private final OrderItemMapper orderItemMapper;

    public OrderCoreService(InventoryMapper inventoryMapper, ProductStatsApi productStatsApi,
                            OrderMapper orderMapper, OrderItemMapper orderItemMapper) {
        this.inventoryMapper = inventoryMapper;
        this.productStatsApi = productStatsApi;
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
    }

    /**
     * 下单事务三写 + 一同步：inventory 条件更新预扣（ADR-06 后库存表归订单域，此处是本地事务）
     * → orders 落单 → order_item 落快照 → sales 经商家域契约同步加销量。
     * 注意顺序：扣减 0 行即库存不足，先抛错后写单——库存闸门必须挡在订单落库之前。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long doCreateOrderTransaction(Orders orders, OrderItem orderItem, Long skuId, Integer quantity) {

        //1、扣减库存（inventory 条件更新，影响行数 = 胜负判定）
        int num = inventoryMapper.lockStock(skuId, quantity);
        if(num == 0 ) {
            throw  new BusinessException(ErrorCode.STOCK_NOT_ENOUGH);
        }

        orderMapper.insert(orders);
        orderItem.setOrderId(orders.getId());
        orderItemMapper.insert(orderItem);

        //2、销量同步（同事务进程内契约；拆分后升级为销量事件，最终一致）
        productStatsApi.addSales(skuId, quantity);

        return orders.getId();
    }


}
