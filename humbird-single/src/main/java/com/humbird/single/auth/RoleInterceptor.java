package com.humbird.single.auth;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.humbird.common.exception.BusinessException;
import com.humbird.common.result.ErrorCode;
import com.humbird.single.user.entity.User;
import com.humbird.single.user.mapper.UserRoleMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Duration;
import java.util.List;

/**
 * 角色校验拦截器：角色结果放缓存（key=roles:{userId}，TTL 60 秒）。
 * 60 秒意味着授/收角色最多延迟一分钟生效——管理后台场景可接受（这是明确取舍）。
 * 要求立刻生效的场景：授/收角色时删 key（AdminUserService），下一请求自然回库。
 */
@Component
public class RoleInterceptor implements HandlerInterceptor {

    /** 角色缓存有效期：权限变化延迟一分钟可接受，换来角色表不再被每个请求查一遍 */
    private static final Duration TTL = Duration.ofSeconds(60);

    private final UserRoleMapper userRoleMapper;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    /** 缓存总开关：application.yml humbird.cache.enabled，false 时每个请求直查角色表（压测基线用） */
    @Value("${humbird.cache.enabled:true}")
    private boolean enabled;

    public RoleInterceptor(UserRoleMapper userRoleMapper, StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.userRoleMapper = userRoleMapper;
        this.redis = redis;
        this.objectMapper = objectMapper;
    }


    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {

        if(!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        RequireRole requireRole = handlerMethod.getMethodAnnotation(RequireRole.class);

        if(requireRole == null) {
            return true;
        }

        Long userId = UserContext.get();

        List<String> roleCodes = loadRoles(userId);

        // admin 是平台运营：拥有所有端的权限（RBAC 的"超级角色"语义，权限仍是数据驱动）
        if (roleCodes.contains("admin")) {
            return true;
        }

        for (String allowed : requireRole.value()) {
            if(roleCodes.contains(allowed)) {
                return true;
            }
        }

        throw new BusinessException(ErrorCode.FORBIDDEN);
    }

    /** 读角色：先缓存后回源，回填带 TTL；开关关闭时直查 DB。缓存数据坏了就删掉当没有；写缓存失败不影响鉴权。 */
    private List<String> loadRoles(Long userId) {
        String key = "roles:" + userId;
        if (!enabled) {
            return userRoleMapper.selectRoleCodesByUserId(userId);
        }
        String cached = redis.opsForValue().get(key);
        if (cached != null) {
            try {
                return objectMapper.readValue(cached, new TypeReference<List<String>>() {});
            } catch (JsonProcessingException e) {
                redis.delete(key);
            }
        }
        List<String> roles = userRoleMapper.selectRoleCodesByUserId(userId);
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(roles), TTL);
        } catch (JsonProcessingException ignored) {
            // 缓存写失败不影响鉴权，直接用 DB 查询结果
        }
        return roles;
    }
}
