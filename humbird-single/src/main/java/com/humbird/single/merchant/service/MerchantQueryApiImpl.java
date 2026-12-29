package com.humbird.single.merchant.service;

import com.humbird.single.merchant.dto.MerchantBrief;
import com.humbird.single.merchant.mapper.MerchantMapper;
import org.springframework.stereotype.Service;

/**
 * MerchantQueryApi 的单体默认实现：包一层 MerchantMapper，同进程直查。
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
        return MerchantBrief.from(merchantMapper.selectById(merchantId));
    }
}
