package com.humbird.single.order.dto;

import com.humbird.single.order.entity.Orders;

import java.time.LocalDateTime;

/**
 * 订单快照：OrderQueryApi 的返回契约。
 * 只暴露调用方真正要用的字段（orderNo/状态/merchantId/地址快照/实付金额），
 * orders 表的其余字段不出订单域——契约越窄，将来换远程调用传输的越少，边界越稳。
 */
public class OrderSnapshot {

    private Long id;
    private String orderNo;
    private Integer status;
    private Long userId;
    private Long merchantId;
    private String addressSnapshot;
    private Long payAmount;
    private LocalDateTime createTime;

    public OrderSnapshot() {
    }

    public static OrderSnapshot from(Orders o) {
        if (o == null) {
            return null;
        }
        OrderSnapshot s = new OrderSnapshot();
        s.id = o.getId();
        s.orderNo = o.getOrderNo();
        s.status = o.getStatus();
        s.userId = o.getUserId();
        s.merchantId = o.getMerchantId();
        s.addressSnapshot = o.getAddressSnapshot();
        s.payAmount = o.getPayAmount();
        s.createTime = o.getCreateTime();
        return s;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getOrderNo() {
        return orderNo;
    }

    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public Long getMerchantId() {
        return merchantId;
    }

    public void setMerchantId(Long merchantId) {
        this.merchantId = merchantId;
    }

    public String getAddressSnapshot() {
        return addressSnapshot;
    }

    public void setAddressSnapshot(String addressSnapshot) {
        this.addressSnapshot = addressSnapshot;
    }

    public Long getPayAmount() {
        return payAmount;
    }

    public void setPayAmount(Long payAmount) {
        this.payAmount = payAmount;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }
}
