package com.humbird.fulfillment.rider.controller;

import com.humbird.common.result.R;
import com.humbird.fulfillment.rider.service.DeliveryPoolApi;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 骑手域内部 API：给出餐落池用（单体商家出餐 → 骑手域抢单池）。
 * 鉴权：InternalTokenFilter 校验 X-Internal-Token（common 提供，/internal/** 自动生效）；
 * 网关路由表不配 /internal/**，外部流量到不了这里。
 * 幂等：uk_order 撞唯一键由 DeliveryPoolApiImpl 吸收，重复调用安全。
 */
@RestController
@RequestMapping("/internal/delivery-orders")
public class InternalDeliveryController {

    private final DeliveryPoolApi deliveryPoolApi;

    public InternalDeliveryController(DeliveryPoolApi deliveryPoolApi) {
        this.deliveryPoolApi = deliveryPoolApi;
    }

    /** 落池：pickupAddress=门店地址（取餐），receiveAddress=下单收货快照 */
    @PostMapping
    public R<Void> create(@RequestBody CreateReq req) {
        deliveryPoolApi.dropIntoPool(req.orderId(), req.pickupAddress(), req.receiveAddress());
        return R.ok();
    }

    public record CreateReq(Long orderId, String pickupAddress, String receiveAddress) {
    }
}
