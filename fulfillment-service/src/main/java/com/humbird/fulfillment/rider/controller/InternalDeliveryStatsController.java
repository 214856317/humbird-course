package com.humbird.fulfillment.rider.controller;

import com.humbird.common.result.R;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.humbird.fulfillment.rider.entity.DeliveryOrder;
import com.humbird.fulfillment.rider.enums.DeliveryStatus;
import com.humbird.fulfillment.rider.mapper.DeliveryOrderMapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 骑手域内部 API：骑手配送统计（单体 admin 的骑手管理页用）。
 * delivery_order 数据已随 2A-04 迁到骑手域，单体的统计改走这里，不再直查表。
 * 读操作容错约定由调用方执行：查不到骑手返回全 0，不抛错。
 */
@RestController
@RequestMapping("/internal/delivery-stats")
public class InternalDeliveryStatsController {

    private final DeliveryOrderMapper deliveryOrderMapper;

    public InternalDeliveryStatsController(DeliveryOrderMapper deliveryOrderMapper) {
        this.deliveryOrderMapper = deliveryOrderMapper;
    }

    @GetMapping("/{riderId}")
    public R<Map<String, Object>> stats(@PathVariable Long riderId) {
        long delivering = deliveryOrderMapper.selectCount(Wrappers.<DeliveryOrder>lambdaQuery()
                .eq(DeliveryOrder::getRiderId, riderId)
                .in(DeliveryOrder::getStatus,
                        DeliveryStatus.CLAIMED.getCode(),
                        DeliveryStatus.PICKED_UP.getCode(),
                        DeliveryStatus.DELIVERING.getCode()));
        long finished = deliveryOrderMapper.selectCount(Wrappers.<DeliveryOrder>lambdaQuery()
                .eq(DeliveryOrder::getRiderId, riderId)
                .eq(DeliveryOrder::getStatus, DeliveryStatus.FINISHED.getCode()));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("deliveringCount", delivering);
        data.put("finishedCount", finished);
        return R.ok(data);
    }
}
