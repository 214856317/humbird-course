package com.humbird.single.merchant.dto;

import com.humbird.single.merchant.entity.Merchant;

/**
 * 门店简报：MerchantQueryApi 的返回契约。
 * 抢单大厅展示只需要门店名和地址——别的字段不出商家域。
 */
public class MerchantBrief {

    private Long id;
    private String storeName;
    private String address;

    public MerchantBrief() {
    }

    public MerchantBrief(Long id, String storeName, String address) {
        this.id = id;
        this.storeName = storeName;
        this.address = address;
    }

    public static MerchantBrief from(Merchant m) {
        if (m == null) {
            return null;
        }
        return new MerchantBrief(m.getId(), m.getStoreName(), m.getAddress());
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
}
