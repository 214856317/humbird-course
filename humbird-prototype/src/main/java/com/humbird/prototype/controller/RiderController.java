package com.humbird.prototype.controller;

import com.humbird.common.result.R;
import com.humbird.prototype.data.ProtoStore;
import com.humbird.prototype.service.ProtoService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 骑手端接口：抢单大厅 / 进行中配送 / 收入。
 * <p>演示身份固定为 ProtoStore.DEMO_RIDER_ID（骑手 101：王师傅）。</p>
 */
@RestController
@RequestMapping("/api/proto/rider")
public class RiderController {

    private final ProtoStore store;
    private final ProtoService service;

    public RiderController(ProtoStore store, ProtoService service) {
        this.store = store;
        this.service = service;
    }

    /** 抢单大厅 = 所有「待取餐」的订单（delivery_order 还没生成的那批） */
    @GetMapping("/grab")
    public R<List<Map<String, Object>>> grabList() {
        synchronized (store.lock) {
            List<Map<String, Object>> list = store.orders.stream()
                    .filter(o -> (Integer) o.get("status") == ProtoStore.ST_READY)
                    .map(o -> {
                        Map<String, Object> merchant = store.findMerchant((Long) o.get("merchantId"));
                        Map<String, Object> g = new LinkedHashMap<>();
                        g.put("orderNo", o.get("orderNo"));
                        g.put("storeName", o.get("storeName"));
                        g.put("pickupAddress", merchant == null ? "" : merchant.get("address"));
                        g.put("receiveAddress", o.get("addressSnapshot"));
                        g.put("distanceKm", 0.5 + (Math.abs(o.get("orderNo").hashCode()) % 7) * 0.3);
                        return g;
                    }).toList();
            return R.ok(List.copyOf(list));
        }
    }

    /** 抢单：待取餐 → 配送中，生成 delivery_order；一单只能被抢一次 */
    @PostMapping("/grab/{orderNo}")
    public R<Map<String, Object>> grab(@PathVariable("orderNo") String orderNo) {
        return R.ok(service.grab(orderNo, ProtoStore.DEMO_RIDER_ID));
    }

    /** 我的进行中配送（delivery_order 未完成的单） */
    @GetMapping("/delivering")
    public R<List<Map<String, Object>>> delivering() {
        synchronized (store.lock) {
            return R.ok(store.deliveries.stream()
                    .filter(d -> ((Number) d.get("riderId")).longValue() == ProtoStore.DEMO_RIDER_ID
                            && !Boolean.TRUE.equals(d.get("finished")))
                    .toList());
        }
    }

    /** 确认送达：订单完成 + 骑手收入入账 */
    @PostMapping("/deliveries/{deliveryNo}/finish")
    public R<Void> finish(@PathVariable("deliveryNo") String deliveryNo) {
        service.finishDelivery(deliveryNo, ProtoStore.DEMO_RIDER_ID);
        return R.ok();
    }

    /** 收入：从已完成的配送单实时累计（真实系统在 T+1 结算表里） */
    @GetMapping("/income")
    public R<Map<String, Object>> income() {
        synchronized (store.lock) {
            List<Map<String, Object>> mine = store.deliveries.stream()
                    .filter(d -> ((Number) d.get("riderId")).longValue() == ProtoStore.DEMO_RIDER_ID
                            && Boolean.TRUE.equals(d.get("finished")))
                    .toList();
            Map<String, Object> i = new LinkedHashMap<>();
            i.put("todayIncome", mine.stream().mapToLong(d -> (Long) d.get("deliveryFee")).sum());
            i.put("todayOrders", mine.size());
            i.put("deliveringCount", store.deliveries.stream()
                    .filter(d -> ((Number) d.get("riderId")).longValue() == ProtoStore.DEMO_RIDER_ID
                            && !Boolean.TRUE.equals(d.get("finished"))).count());
            return R.ok(i);
        }
    }

    /** 收入明细：已完成配送单逐条列出（收入页可对账） */
    @GetMapping("/completed")
    public R<List<Map<String, Object>>> completed() {
        synchronized (store.lock) {
            List<Map<String, Object>> list = store.deliveries.stream()
                    .filter(d -> ((Number) d.get("riderId")).longValue() == ProtoStore.DEMO_RIDER_ID
                            && Boolean.TRUE.equals(d.get("finished")))
                    .map(d -> {
                        Map<String, Object> row = new LinkedHashMap<>();
                        row.put("deliveryNo", d.get("deliveryNo"));
                        row.put("orderNo", d.get("orderNo"));
                        row.put("storeName", d.get("storeName"));
                        row.put("receiveAddress", d.get("receiveAddress"));
                        row.put("deliveryFee", d.get("deliveryFee"));
                        row.put("finishTime", d.get("finishTime"));
                        return row;
                    }).toList();
            return R.ok(List.copyOf(list));
        }
    }
}
