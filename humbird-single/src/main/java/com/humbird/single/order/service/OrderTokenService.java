package com.humbird.single.order.service;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

/**
 * 下单幂等令牌（Redis 版）：token -> 下单人 userId。
 * 关键纪律还是"校验即消费"：GETDEL 一条命令同时完成取值和删除，天然原子，
 * 和原来 Map.remove 的语义完全对应——分两步写（先 GET 再 DEL）并发下两个请求都能过，幂等失效。
 * 换成 Redis 之后：应用重启令牌不丢（5 分钟 TTL 内）、多实例部署也能共用同一份。
 */
@Component
public class OrderTokenService {

    /** 令牌有效期 5 分钟：用户从拿令牌到提交订单的窗口 */
    private static final Duration TTL = Duration.ofMinutes(5);

    private final StringRedisTemplate redis;

    public OrderTokenService(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** 发放一次性令牌，记录所属用户 */
    public String issue(Long userId) {
        String token = UUID.randomUUID().toString();
        redis.opsForValue().set("otoken:" + token, String.valueOf(userId), TTL);
        return token;
    }

    /**
     * 校验即消费：GETDEL 取走即焚。
     * @return 令牌所属 userId；令牌不存在（重复提交/伪造/已过期）返回 null，调用方抛 4003
     */
    public Long consume(String token) {
        if (token == null) {
            return null;
        }
        String value = redis.opsForValue().getAndDelete("otoken:" + token);
        return value == null ? null : Long.valueOf(value);
    }
}
