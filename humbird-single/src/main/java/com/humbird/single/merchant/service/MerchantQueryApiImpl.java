package com.humbird.single.merchant.service;

import com.humbird.common.api.MerchantQueryApi;
import com.humbird.common.api.dto.MerchantBrief;
import com.humbird.single.merchant.entity.Merchant;
import com.humbird.single.merchant.mapper.MerchantMapper;
import org.springframework.stereotype.Service;

/**
 * MerchantQueryApi 的单体默认实现：包一层 MerchantMapper，同进程直查。
 * from(entity) 工厂留在实现类里——common 的契约 DTO 不许 import 单体的实体。
 * 拆分后换成对 merchant-service 的远程调用（抢单大厅侧再加本地缓存），接口签名不变。
 */
@Service
public class MerchantQueryApiImpl implements MerchantQueryApi {

    private final MerchantMapper merchantMapper;

    public MerchantQueryApiImpl(MerchantMapper merchantMapper) {
        this.merchantMapper = merchantMapper;
    }

    @Override
    public MerchantBrief getMerchant(Long merchantId) {
        Merchant m = merchantMapper.selectById(merchantId);
        if (m == null) {
            return null;
        }
        MerchantBrief b = new MerchantBrief();
        b.setId(m.getId());
        b.setStoreName(m.getStoreName());
        b.setAddress(m.getAddress());
        b.setUserId(m.getUserId());
        return b;
    }
}
