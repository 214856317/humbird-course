package com.humbird.single.merchant.service;

import com.humbird.single.merchant.dto.MerchantBrief;

/**
 * 商家只读查询契约：其他域要看门店信息（如骑手抢单大厅展示），从这里拿简报，不许摸 MerchantMapper。
 * 数据 owner 是商家域，接口立在商家域。
 */
public interface MerchantQueryApi {

    /** 按门店 ID 查门店简报，不存在返回 null */
    MerchantBrief getMerchant(Long merchantId);
}
