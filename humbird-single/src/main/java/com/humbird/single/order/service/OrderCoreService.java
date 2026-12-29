package com.humbird.single.order.service;

import com.humbird.common.exception.BusinessException;
import com.humbird.common.result.ErrorCode;
import com.humbird.single.order.entity.OrderItem;
import com.humbird.single.order.entity.Orders;
import com.humbird.single.order.mapper.OrderItemMapper;
import com.humbird.single.order.mapper.OrderMapper;
import com.humbird.single.merchant.mapper.ProductSkuMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderCoreService {

    private final ProductSkuMapper productSkuMapper;

    private final OrderMapper orderMapper;

    private final OrderItemMapper orderItemMapper;

    public OrderCoreService(ProductSkuMapper productSkuMapper, OrderMapper orderMapper,
                            OrderItemMapper orderItemMapper) {
        this.productSkuMapper = productSkuMapper;
        this.orderMapper = orderMapper;
        this.orderItemMapper = orderItemMapper;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long doCreateOrderTransaction(Orders orders, OrderItem orderItem, Long skuId, Integer quantity) {

        //1、扣减库存
        int num = productSkuMapper.lockStock(skuId, quantity);
        if(num == 0 ) {
            throw  new BusinessException(ErrorCode.STOCK_NOT_ENOUGH);
        }

        orderMapper.insert(orders);
        orderItem.setOrderId(orders.getId());
        orderItemMapper.insert(orderItem);

        return orders.getId();
    }


}
