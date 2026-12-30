package com.humbird.single.merchant.dto;

import com.humbird.single.merchant.entity.Merchant;

/**
 * 门店简报：MerchantQueryApi 的返回契约。
 * 门店名/地址给抢单大厅展示，userId 给支付域找推送目标——其余字段不出商家域。
 */
public class MerchantBrief {

    private Long id;
    private String storeName;
    private String address;
    private Long userId;

    public MerchantBrief() {
    }

    public MerchantBrief(Long id, String storeName, String address, Long userId) {
        this.id = id;
        this.storeName = storeName;
        this.address = address;
        this.userId = userId;
    }

    public static MerchantBrief from(Merchant m) {
        if (m == null) {
            return null;
        }
        return new MerchantBrief(m.getId(), m.getStoreName(), m.getAddress(), m.getUserId());
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getStoreName() {
        return storeName;
    }

    public void setStoreName(String storeName) {
        this.storeName = storeName;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }
}
