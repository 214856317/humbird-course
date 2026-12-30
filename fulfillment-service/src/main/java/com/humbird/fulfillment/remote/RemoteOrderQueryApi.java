package com.humbird.fulfillment.remote;

import com.humbird.common.api.OrderQueryApi;
import com.humbird.common.api.dto.OrderItemSnapshot;
import com.humbird.common.api.dto.OrderSnapshot;
import com.humbird.common.result.R;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;

/**
 * OrderQueryApi 的远程实现：订单只读走单体的 /internal/orders（快照读 + 状态流转同源）。
 * 读操作容错（课件纪律）：远程失败不炸本进程——getOrder 返回 null、getOrders 返回空列表，
 * 大厅少展示一笔、收入少算一笔，都不产生脏数据；写路径才需要抛错回滚。
 * 契约的其余方法（按单号查/明细/商家列表）履约域用不到，先不支持——
 * 用到的那天再加，契约保持最小暴露。
 */
@Slf4j
@Service
public class RemoteOrderQueryApi implements OrderQueryApi {

    private final WebClient webClient;

    public RemoteOrderQueryApi(WebClient.Builder loadBalancedWebClientBuilder) {
        this.webClient = loadBalancedWebClientBuilder
                .baseUrl("http://humbird-single").build();
    }

    @Override
    public OrderSnapshot getOrder(Long orderId) {
        try {
            R<OrderSnapshot> r = webClient.get()
                    .uri("/internal/orders/{id}", orderId)
                    .header("X-Internal-Token", TokenHolder.token())
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<R<OrderSnapshot>>() {})
                    .block();
            return r == null || r.getCode() != 0 ? null : r.getData();
        } catch (Exception e) {
            log.warn("[订单快照] 远程读失败，按无单处理：orderId={} err={}", orderId, e.getMessage());
            return null;
        }
    }

    @Override
    public List<OrderSnapshot> getOrders(List<Long> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) {
            return List.of();
        }
        String ids = orderIds.stream().map(String::valueOf)
                .reduce((a, b) -> a + "," + b).orElse("");
        try {
            R<List<OrderSnapshot>> r = webClient.get()
                    .uri("/internal/orders?ids=" + ids)
                    .header("X-Internal-Token", TokenHolder.token())
                    .retrieve()
                    .bodyToMono(new ParameterizedTypeReference<R<List<OrderSnapshot>>>() {})
                    .block();
            return r == null || r.getCode() != 0 || r.getData() == null ? List.of() : r.getData();
        } catch (Exception e) {
            log.warn("[订单快照] 批量远程读失败，按空处理：size={} err={}", orderIds.size(), e.getMessage());
            return List.of();
        }
    }

    @Override
    public OrderSnapshot getByOrderNo(String orderNo) {
        throw new UnsupportedOperationException("履约域不需要按单号查订单（契约最小暴露）");
    }

    @Override
    public List<OrderItemSnapshot> getItems(Long orderId) {
        throw new UnsupportedOperationException("履约域不需要订单明细（契约最小暴露）");
    }

    @Override
    public List<OrderSnapshot> listByMerchant(Long merchantId, Integer status) {
        throw new UnsupportedOperationException("履约域不需要商家订单列表（契约最小暴露）");
    }

    @Override
    public java.util.Map<Integer, Long> countByStatusForMerchant(Long merchantId) {
        throw new UnsupportedOperationException("履约域不需要商家订单计数（契约最小暴露）");
    }
}
