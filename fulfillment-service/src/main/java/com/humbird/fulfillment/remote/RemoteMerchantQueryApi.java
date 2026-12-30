package com.humbird.fulfillment.remote;

import com.humbird.common.api.MerchantQueryApi;
import com.humbird.common.api.dto.MerchantBrief;
import com.humbird.common.result.R;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * MerchantQueryApi 的远程实现：抢单大厅拼门店名/地址走单体的 /internal/merchants/{id}。
 * 读容错：查不到/调失败返回 null——大厅该项留空展示，不影响抢单资格。
 */
@Slf4j
@Service
public class RemoteMerchantQueryApi implements MerchantQueryApi {

    private final WebClient webClient;

    public RemoteMerchantQueryApi(WebClient.Builder loadBalancedWebClientBuilder) {
        this.webClient = loadBalancedWebClientBuilder
                .baseUrl("http://humbird-single").build();
    }

    @Override
    public MerchantBrief getMerchant(Long merchantId) {
        try {
            R<MerchantBrief> r = webClient.get()
                    .uri("/internal/merchants/{id}", merchantId)
                    .header("X-Internal-Token", TokenHolder.token())
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<R<MerchantBrief>>() {})
                    .block();
            return r == null || r.getCode() != 0 ? null : r.getData();
        } catch (Exception e) {
            log.warn("[门店信息] 远程读失败，大厅留空展示：merchantId={} err={}", merchantId, e.getMessage());
            return null;
        }
    }
}
