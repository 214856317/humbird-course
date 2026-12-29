package com.humbird.single.user.service;

import com.humbird.single.user.dto.UserBrief;
import com.humbird.single.user.mapper.UserMapper;
import org.springframework.stereotype.Service;

/**
 * UserQueryApi 的单体默认实现：包一层 UserMapper，同进程直查。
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
        return UserBrief.from(userMapper.selectById(riderId));
    }
}
