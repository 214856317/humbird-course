package com.humbird.fulfillment.remote;

import com.humbird.common.api.UserQueryApi;
import com.humbird.common.api.dto.UserBrief;
import com.humbird.common.result.R;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * UserQueryApi 的远程实现：抢单时补骑手署名信息走单体的 /internal/users/riders/{id}。
 * 读容错：查不到/调失败返回 null——署名照常进行，姓名电话留空（非关键路径）。
 */
@Slf4j
@Service
public class RemoteUserQueryApi implements UserQueryApi {

    private final WebClient webClient;

    public RemoteUserQueryApi(WebClient.Builder loadBalancedWebClientBuilder) {
        this.webClient = loadBalancedWebClientBuilder
                .baseUrl("http://humbird-single").build();
    }

    @Override
    public UserBrief getRider(Long riderId) {
        try {
            R<UserBrief> r = webClient.get()
                    .uri("/internal/users/riders/{id}", riderId)
                    .header("X-Internal-Token", TokenHolder.token())
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<R<UserBrief>>() {})
                    .block();
            return r == null || r.getCode() != 0 ? null : r.getData();
        } catch (Exception e) {
            log.warn("[骑手信息] 远程读失败，署名留空：riderId={} err={}", riderId, e.getMessage());
            return null;
        }
    }
}
