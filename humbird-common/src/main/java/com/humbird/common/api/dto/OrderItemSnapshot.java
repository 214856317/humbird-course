package com.humbird.common.api.dto;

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

    public void setSkuId(Long skuId) {
        this.skuId = skuId;
    }

    public void setSpuName(String spuName) {
        this.spuName = spuName;
    }

    public void setSkuName(String skuName) {
        this.skuName = skuName;
    }

    public void setPrice(Long price) {
        this.price = price;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }
}
