package com.humbird.single.user.service;

import com.humbird.common.api.UserQueryApi;
import com.humbird.common.api.dto.UserBrief;
import com.humbird.single.user.entity.User;
import com.humbird.single.user.mapper.UserMapper;
import org.springframework.stereotype.Service;

/**
 * UserQueryApi 的单体默认实现：包一层 UserMapper，同进程直查。
 * from(entity) 工厂留在实现类里——common 的契约 DTO 不许 import 单体的实体。
 * 拆分后换成对 user-service 的远程调用，接口签名不变。
 */
@Service
public class UserQueryApiImpl implements UserQueryApi {

    private final UserMapper userMapper;

    public UserQueryApiImpl(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public UserBrief getRider(Long riderId) {
        User u = userMapper.selectById(riderId);
        if (u == null) {
            return null;
        }
        UserBrief b = new UserBrief();
        b.setId(u.getId());
        b.setNickname(u.getNickname());
        b.setPhone(u.getPhone());
        return b;
    }
}
