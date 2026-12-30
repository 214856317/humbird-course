package com.humbird.single.order.dto;

import com.humbird.single.order.entity.OrderItem;

/**
 * 订单明细快照：OrderQueryApi.getItems 的返回契约。
 * 退款回滚要用的字段（skuId/quantity）与展示字段（名称/单价）全在这里，order_item 其余字段不出订单域。
 */
public class OrderItemSnapshot {

    private Long skuId;
    private String spuName;
    private String skuName;
    private Long price;
    private Integer quantity;

    public OrderItemSnapshot() {
    }

    public static OrderItemSnapshot from(OrderItem i) {
        OrderItemSnapshot s = new OrderItemSnapshot();
        s.skuId = i.getSkuId();
        s.spuName = i.getSpuName();
        s.skuName = i.getSkuName();
        s.price = i.getPrice();
        s.quantity = i.getQuantity();
        return s;
    }

    public Long getSkuId() {
        return skuId;
    }

    public String getSpuName() {
        return spuName;
    }

    public String getSkuName() {
        return skuName;
    }

    public Long getPrice() {
        return price;
    }

    public Integer getQuantity() {
        return quantity;
    }
}
