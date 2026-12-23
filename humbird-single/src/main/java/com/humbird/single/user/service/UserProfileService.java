package com.humbird.single.user.service;

import com.humbird.single.user.entity.User;
import com.humbird.single.user.mapper.UserMapper;
import com.humbird.single.user.mapper.UserRoleMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 用户身份查询：登录用户的资料与角色集合。
 * 查询收进 service——查询同样是业务（读模型拼装、缺省兜底），控制器只做转发。
 */
@Service
public class UserProfileService {

    private final UserMapper userMapper;
    private final UserRoleMapper userRoleMapper;

    public UserProfileService(UserMapper userMapper, UserRoleMapper userRoleMapper) {
        this.userMapper = userMapper;
        this.userRoleMapper = userRoleMapper;
    }

    /** 登录用户的身份与角色集合：前端据此决定能进哪个端的界面（后端 @RequireRole 仍是最终防线）。 */
    public Map<String, Object> identity(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            return Map.of("userId", userId, "username", "", "nickname", "", "roles", new ArrayList<String>());
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("userId", user.getId());
        data.put("username", user.getUsername());
        data.put("nickname", user.getNickname());
        data.put("roles", userRoleMapper.selectRoleCodesByUserId(userId));
        return data;
    }
}
