package com.humbird.single.user.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.humbird.single.user.entity.Address;
import com.humbird.single.user.mapper.AddressMapper;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 收货地址编排：列表 / 新增（含默认地址唯一性维护）。
 * 首个地址强制默认；新设默认地址时把旧默认清掉——is_default 全表至多一个 1，
 * 这条约束是业务规则，收进 service，控制器只做转发。
 */
@Service
public class AddressService {

    private final AddressMapper addressMapper;

    public AddressService(AddressMapper addressMapper) {
        this.addressMapper = addressMapper;
    }

    /** 只查自己的地址——数据隔离靠 userId 过滤，不靠前端传 id。 */
    public List<Address> list(Long userId) {
        return addressMapper.selectList(Wrappers.<Address>lambdaQuery()
                .eq(Address::getUserId, userId)
                .orderByDesc(Address::getIsDefault)
                .orderByAsc(Address::getId));
    }

    public Long save(Long userId, Address address) {
        address.setUserId(userId);
        // 首个地址强制默认；新设默认地址时把旧默认清掉——is_default 全表至多一个 1
        Long count = addressMapper.selectCount(Wrappers.<Address>lambdaQuery().eq(Address::getUserId, userId));
        if (count == 0 || address.getIsDefault() == 1) {
            Address old = addressMapper.selectOne(Wrappers.<Address>lambdaQuery()
                    .eq(Address::getUserId, userId).eq(Address::getIsDefault, 1));
            if (old != null) {
                old.setIsDefault(0);
                addressMapper.updateById(old);
            }
            address.setIsDefault(1);
        }
        addressMapper.insert(address);
        return address.getId();
    }
}
