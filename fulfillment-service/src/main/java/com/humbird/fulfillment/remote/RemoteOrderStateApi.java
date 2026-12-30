package com.humbird.fulfillment.remote;


import com.humbird.common.api.OrderStateApi;
import com.humbird.common.exception.BusinessException;
import com.humbird.common.result.R;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.StreamingHttpOutputMessage;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.LocalDateTime;


@Service
public class RemoteOrderStateApi implements OrderStateApi {

    private final WebClient webClient;

    public RemoteOrderStateApi(WebClient.Builder loadBalancedWebClientBuilder) {
        this.webClient = loadBalancedWebClientBuilder
                .baseUrl("http://humbird-single").build();
    }

    @Override
    public void transition(Long orderId, int toStatus, int operatorType, Long operatorId, String remark) {
        Body body = new Body(toStatus, null, operatorType, operatorId, remark);
        R<Void> r = webClient.post()
                .uri("/internal/orders/{id}/transition", orderId)
                .header("X-Internal-Token", TokenHolder.token())
                .bodyValue(body)
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<R<Void>>() {})
                .block();
        unwrap(r);
    }



    @Override
    public boolean transitionIfStatus(Long orderId, int fromStatus, int toStatus, int operatorType, Long operatorId, String remark) {
        Body body = new Body(toStatus, fromStatus, operatorType, operatorId, remark);
        R<Boolean> r = webClient.post()
                .uri("/internal/orders/{id}/transition-cas", orderId)
                .header("X-Internal-Token", TokenHolder.token())
                .bodyValue(body)
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<R<Boolean>>() {})
                .block();
        unwrap(r);
        return Boolean.TRUE.equals(r.getData());
    }


    @Override
    public void markPaid(Long orderId, LocalDateTime payTime) {

    }


    private void unwrap(R<?> r) {
        if (r == null) {
            throw new IllegalStateException("订单内部 API 无响应");
        }
        if (r.getCode() != 0) {
            throw new BusinessException(r.getCode(), r.getMessage());
        }
    }

    /** 内部 API 请求体：toStatus 必填，fromStatus 仅 CAS 用 */
    public record Body(Integer toStatus, Integer fromStatus, Integer operatorType,
                       Long operatorId, String remark) {
    }
}
