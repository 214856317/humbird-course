package com.humbird.single.merchant.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.humbird.common.exception.BusinessException;
import com.humbird.common.result.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * 菜单缓存（Cache Aside）：缓存代码只写在这一个类里。
 * 读：先查缓存，没有就返回 null，由调用方查库后调 put 回填；
 * 写：业务方改完数据库后调 evict 删缓存（删，不是改——下次读回源拿最新值）。
 * TTL 5 分钟：主动删是第一道手段，TTL 是保险，漏删了数据也会自己过期。
 * 总开关 humbird.cache.enabled=false 时三个方法全部退化为直查 DB（压测基线用）。
 */
@Service
public class MenuCacheService {

    /** 过期时间 5 分钟：菜单改得不频繁，5 分钟内没删掉的最多脏 5 分钟 */
    private static final Duration TTL = Duration.ofMinutes(5);

    /** 缓存总开关：application.yml humbird.cache.enabled，默认 true；压测对比时切 false */
    @Value("${humbird.cache.enabled:true}")
    private boolean enabled;

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public MenuCacheService(StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    private String key(Long merchantId) {
        return "menu:" + merchantId;
    }

    /**
     * 读缓存：命中返回菜单 JSON 反序列化结果；未命中（或缓存数据坏了）返回 null。
     */
    public List<Map<String, Object>> get(Long merchantId) {
        if (!enabled) {
            return null;
        }
        String json = redis.opsForValue().get(key(merchantId));
        if (json == null) {
            return null;
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<Map<String, Object>>>() {});
        } catch (JsonProcessingException e) {
            redis.delete(key(merchantId));
            return null;
        }
    }

    /** 回填：查库的结果放进缓存，必须带 TTL。开关关闭时空操作。 */
    public void put(Long merchantId, List<Map<String, Object>> menu) {
        if (!enabled) {
            return;
        }
        try {
            redis.opsForValue().set(key(merchantId), objectMapper.writeValueAsString(menu), TTL);
        } catch (JsonProcessingException e) {
            throw new BusinessException(ErrorCode.PARAM_INVALID.getCode(), "菜单序列化失败");
        }
    }

    /** 删缓存：商家改菜、上下架后调用。开关关闭时空操作。 */
    public void evict(Long merchantId) {
        if (!enabled) {
            return;
        }
        redis.delete(key(merchantId));
    }
}
