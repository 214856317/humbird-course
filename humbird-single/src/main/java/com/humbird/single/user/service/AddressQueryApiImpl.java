package com.humbird.single.user.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.humbird.common.exception.BusinessException;
import com.humbird.common.result.ErrorCode;
import com.humbird.single.user.dto.AddressBrief;
import com.humbird.single.user.entity.Address;
import com.humbird.single.user.mapper.AddressMapper;
import org.springframework.stereotype.Service;

/**
 * AddressQueryApi 的单体默认实现：包一层用户域自己的 Mapper，同进程直查。
 * 拆分后这个类换成对 user-service 内部 API 的远程调用，接口签名不变。
 */
@Service
public class AddressQueryApiImpl implements AddressQueryApi {

    private final AddressMapper addressMapper;

    public AddressQueryApiImpl(AddressMapper addressMapper) {
        this.addressMapper = addressMapper;
    }

    @Override
    public AddressBrief resolveForOrder(Long userId, Long addressId) {
        Address address;
        if (addressId == null) {
            address = addressMapper.selectOne(Wrappers.<Address>lambdaQuery()
                    .eq(Address::getUserId, userId)
                    .eq(Address::getIsDefault, 1)
                    .last("LIMIT 1"));
        } else {
            address = addressMapper.selectById(addressId);
        }
        // 归属校验是用户域的规则：查不到 / 不是本人的地址，调用方拿到的都是同一个异常
        if (address == null || !address.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.ADDRESS_NOT_FOUND);
        }
        return AddressBrief.from(address);
    }
}
