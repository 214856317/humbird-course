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
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 菜单缓存（Cache Aside + 延迟双删）：缓存代码只写在这一个类里。
 * 读：先查缓存，没有就返回 null，由调用方查库后调 put 回填；
 * 写：业务方改完数据库后调 evict 删缓存（删，不是改——下次读回源拿最新值）。
 * TTL 5 分钟：主动删是第一道手段，TTL 是保险，漏删了数据也会自己过期。
 * 总开关 humbird.cache.enabled=false 时三个方法全部退化为直查 DB（压测基线用）。
 *
 * 为什么删两次（延迟双删）：只删一次有回填窗口——写库与删缓存的间隙里，
 * 读请求可能拿着旧库值把缓存回填回去，脏数据要等 TTL 才消失。
 * 所以 evict 先删一次，再延迟 500ms 删第二次：就算窗口里被回填了旧值，
 * 第二删也会把它扫掉。候选方案还有 binlog 订阅异步删（解耦但要引入中间件），本课未选。
 */
@Service
public class MenuCacheService {

    /** 过期时间 5 分钟：菜单改得不频繁，5 分钟内没删掉的最多脏 5 分钟 */
    private static final Duration TTL = Duration.ofMinutes(5);

    /** 延迟双删的第二删延迟：略大于一次"读库+回填"的耗时即可，本机演示取 500ms */
    private static final long DOUBLE_DELETE_DELAY_MS = 500;

    /** 延迟双删的第二删调度器：单线程守护线程，应用退出不拦路 */
    private final ScheduledExecutorService doubleDeleteExecutor =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "menu-cache-double-delete");
                t.setDaemon(true);
                return t;
            });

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

    /**
     * 删缓存（延迟双删）：先立刻删一次，再延迟删一次。
     * 第一删让后续新请求尽快回源拿新值；第二删清扫回填窗口里被旧值占住的缓存。
     * 第二删失败不重试也不影响主流程——TTL 兜住（注意：延迟双删降低脏窗口，TTL 仍是最终保险）。
     */
    public void evict(Long merchantId) {
        if (!enabled) {
            return;
        }
        redis.delete(key(merchantId));
        doubleDeleteExecutor.schedule(
                () -> {
                    try {
                        redis.delete(key(merchantId));
                    } catch (Exception ignored) {
                        // 第二删失败交给 TTL，不打扰业务
                    }
                },
                DOUBLE_DELETE_DELAY_MS, TimeUnit.MILLISECONDS);
    }
}
