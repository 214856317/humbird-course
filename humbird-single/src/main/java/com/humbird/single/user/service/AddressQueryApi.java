package com.humbird.single.user.service;

import com.humbird.single.user.dto.AddressBrief;

/**
 * 收货地址查询契约（用户域对外）。
 * 其他域下单要"解析一条收货地址"，从这里拿简报，不许摸 AddressMapper。
 * 数据 owner 是用户域，接口立在用户域；拆分后本接口升格为 user-service 的内部 API。
 */
public interface AddressQueryApi {

    /**
     * 为下单解析一条收货地址：addressId 为空取该用户默认地址，否则按 ID 取。
     * 归属校验（地址必须属于本人）是用户域的规则，收在 owner 侧——
     * 查不到 / 不是本人的地址统一抛 4001（ADDRESS_NOT_FOUND）。
     */
    AddressBrief resolveForOrder(Long userId, Long addressId);
}
