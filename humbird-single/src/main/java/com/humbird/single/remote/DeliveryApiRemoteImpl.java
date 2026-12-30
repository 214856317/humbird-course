package com.humbird.single.remote;

import com.humbird.common.api.DeliveryApi;
import com.humbird.common.result.R;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * DeliveryApi 的远程实现：落池不再写本地的 delivery_order 表，
 * 改调 fulfillment-service 的 /internal/delivery-orders（服务间令牌鉴权）。
 * 写操作失败快速抛错——调用方（商家出餐事务）收到异常整体回滚，本地不留半截状态。
 * 幂等在骑手域侧吸收（uk_order 撞唯一键返回成功），这里不需要重试。
 */
@Slf4j
@Service
public class DeliveryApiRemoteImpl implements DeliveryApi {

    private final WebClient webClient;
    private final String internalToken;

    public DeliveryApiRemoteImpl(WebClient.Builder loadBalancedWebClientBuilder,
                                 @Value("${humbird.internal-token}") String internalToken) {
        this.webClient = loadBalancedWebClientBuilder
                .baseUrl("http://fulfillment-service").build();
        this.internalToken = internalToken;
    }

    @Override
    public void createPoolRecord(Long orderId, String pickupAddress, String receiveAddress) {
        Body body = new Body(orderId, pickupAddress, receiveAddress);
        R<Void> r = webClient.post()
                .uri("/internal/delivery-orders")
                .header("X-Internal-Token", internalToken)
                .bodyValue(body)
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<R<Void>>() {})
                .block();
        if (r == null) {
            throw new IllegalStateException("落池内部 API 无响应");
        }
        if (r.getCode() != 0) {
            // 业务失败（含骑手域校验拒绝）也按失败抛——出餐事务回滚，重试出餐是安全的
            log.error("[出餐落池] 骑手域拒绝：orderId={} code={} msg={}", orderId, r.getCode(), r.getMessage());
            throw new IllegalStateException("落池失败：" + r.getMessage());
        }
        log.info("[出餐落池] 已送达骑手域：orderId={}", orderId);
    }

    /** 落池请求体：三要素齐了，其余字段由骑手域按自己的状态机补 */
    public record Body(Long orderId, String pickupAddress, String receiveAddress) {
    }
}
