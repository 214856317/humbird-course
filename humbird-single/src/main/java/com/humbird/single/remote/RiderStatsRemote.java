package com.humbird.single.remote;

import com.humbird.common.result.R;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.Map;

/**
 * 骑手配送统计远程实现：delivery_order 已归骑手域（2A-04 迁库），
 * admin 的骑手管理页改调 fulfillment-service 的 /internal/delivery-stats/{riderId}。
 * 读操作容错：调用失败不炸页面，按 0 处理并记 warn——统计口径可容忍短暂失真。
 */
@Slf4j
@Service
public class RiderStatsRemote {

    private final WebClient webClient;
    private final String internalToken;

    public RiderStatsRemote(WebClient.Builder loadBalancedWebClientBuilder,
                            @Value("${humbird.internal-token}") String internalToken) {
        this.webClient = loadBalancedWebClientBuilder
                .baseUrl("http://fulfillment-service").build();
        this.internalToken = internalToken;
    }

    /** @return [deliveringCount, finishedCount]；调用失败返回 [0, 0] */
    public long[] stats(Long riderId) {
        try {
            R<Map<String, Object>> r = webClient.get()
                    .uri("/internal/delivery-stats/{riderId}", riderId)
                    .header("X-Internal-Token", internalToken)
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<R<Map<String, Object>>>() {})
                    .block();
            if (r == null || r.getCode() != 0 || r.getData() == null) {
                log.warn("[骑手统计] 远程返回异常，按 0 处理：riderId={}", riderId);
                return new long[]{0, 0};
            }
            return new long[]{
                    ((Number) r.getData().getOrDefault("deliveringCount", 0)).longValue(),
                    ((Number) r.getData().getOrDefault("finishedCount", 0)).longValue()
            };
        } catch (Exception e) {
            log.warn("[骑手统计] 远程调用失败，按 0 处理：riderId={} err={}", riderId, e.getMessage());
            return new long[]{0, 0};
        }
    }
}
