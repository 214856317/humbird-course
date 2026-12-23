package com.humbird.single.order.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 下单幂等令牌：token -> 下单人 userId。
 * 关键纪律是"校验即消费"：取值和删除必须一条命令完成——
 * 分两步写（先 GET 再 DEL）并发下两个请求都能过，幂等失效。
 * 两种实现按 humbird.cache.enabled 切换：
 *   true  —— Redis 版：SET 带过期 + GETDEL 原子取走即焚；重启令牌不丢、多实例共用（默认）
 *   false —— 内存版：ConcurrentHashMap.put + remove，单体够用，重启即丢（压测基线/对比用）
 */
@Component
public class OrderTokenService {

    /** 令牌有效期 5 分钟：用户从拿令牌到提交订单的窗口 */
    private static final Duration TTL = Duration.ofMinutes(5);

    private final StringRedisTemplate redis;
    private final ConcurrentHashMap<String, String> localTokens = new ConcurrentHashMap<>();

    /** 缓存总开关：true 走 Redis，false 走进程内 Map */
    @Value("${humbird.cache.enabled:true}")
    private boolean enabled;

    public OrderTokenService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** 发放一次性令牌，记录所属用户 */
    public String issue(Long userId) {
        String token = UUID.randomUUID().toString();
        if (enabled) {
            redis.opsForValue().set("otoken:" + token, String.valueOf(userId), TTL);
        } else {
            localTokens.put(token, String.valueOf(userId));
        }
        return token;
    }

    /**
     * 校验即消费：取走即焚（Redis GETDEL / Map.remove 都是原子操作）。
     * @return 令牌所属 userId；令牌不存在（重复提交/伪造/已过期）返回 null，调用方抛 4003
     */
    public Long consume(String token) {
        if (token == null) {
            return null;
        }
        String value = enabled
                ? redis.opsForValue().getAndDelete("otoken:" + token)
                : localTokens.remove(token);
        return value == null ? null : Long.valueOf(value);
    }
}
