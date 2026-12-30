package com.humbird.single.user.dto;

import com.humbird.single.user.entity.Address;

/**
 * 地址简报：AddressQueryApi 的返回契约。
 * 下单冻结地址快照需要的字段全在这里，address 表其余字段不出用户域。
 */
public class AddressBrief {

    private Long id;
    private Long userId;
    private String receiver;
    private String phone;
    private String province;
    private String city;
    private String detail;

    public AddressBrief() {
    }

    public static AddressBrief from(Address a) {
        AddressBrief b = new AddressBrief();
        b.id = a.getId();
        b.userId = a.getUserId();
        b.receiver = a.getReceiver();
        b.phone = a.getPhone();
        b.province = a.getProvince();
        b.city = a.getCity();
        b.detail = a.getDetail();
        return b;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getReceiver() {
        return receiver;
    }

    public String getPhone() {
        return phone;
    }

    public String getProvince() {
        return province;
    }

    public String getCity() {
        return city;
    }

    public String getDetail() {
        return detail;
    }
}
