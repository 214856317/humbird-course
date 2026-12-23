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
 * 平台运营端接口：平台看板 / 商家审核 / 用户管理 / 骑手管理。
 * 所有数字实时从内存库聚合——真实系统这里走数仓/OLAP，演示里直接 stream 算。
 */
@RestController
@RequestMapping("/api/proto/ops")
public class OpsController {

    private final ProtoStore store;
    private final ProtoService service;

    public OpsController(ProtoStore store, ProtoService service) {
        this.store = store;
        this.service = service;
    }

    /** 平台看板：GMV 口径 = 已支付及之后状态（不含待支付/已取消）的实付金额之和 */
    @GetMapping("/dashboard")
    public R<Map<String, Object>> dashboard() {
        synchronized (store.lock) {
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("merchantCount", store.merchants.stream()
                    .filter(m -> "通过".equals(m.get("auditStatus"))).count());
            d.put("pendingAudit", store.merchants.stream()
                    .filter(m -> "待审核".equals(m.get("auditStatus"))).count());
            d.put("userCount", store.users.size());
            d.put("riderCount", store.riders.size());
            d.put("todayOrders", store.orders.size());
            d.put("todayGmv", store.orders.stream()
                    .filter(o -> (Integer) o.get("status") >= ProtoStore.ST_PAID
                            && (Integer) o.get("status") != ProtoStore.ST_CANCELLED)
                    .mapToLong(o -> (Long) o.get("payAmount")).sum());
            d.put("deliveringCount", store.deliveries.stream()
                    .filter(d2 -> !Boolean.TRUE.equals(d2.get("finished"))).count());
            return R.ok(d);
        }
    }

    /** 平台订单：全平台所有订单（倒序，运营排查用——真实系统走 ES/数仓，原型直接 stream） */
    @GetMapping("/orders")
    public R<List<Map<String, Object>>> orders() {
        synchronized (store.lock) {
            List<Map<String, Object>> list = new java.util.ArrayList<>();
            for (Map<String, Object> o : store.orders) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("orderNo", o.get("orderNo"));
                row.put("storeName", o.get("storeName"));
                row.put("userName", o.get("userName"));
                row.put("payAmount", o.get("payAmount"));
                row.put("statusText", o.get("statusText"));
                row.put("addressSnapshot", o.get("addressSnapshot"));
                row.put("createTime", o.get("createTime"));
                list.add(row);
            }
            java.util.Collections.reverse(list);
            return R.ok(list);
        }
    }

    /** 商家审核列表：全量返回，前端按 auditStatus 分「待审核 / 已通过 / 已驳回」 */
    @GetMapping("/merchants/audit")
    public R<List<Map<String, Object>>> auditList() {
        synchronized (store.lock) {
            return R.ok(List.copyOf(store.merchants));
        }
    }

    /** 审核：通过 → 用户端立即可见；驳回 → 用户端过滤掉 */
    @PostMapping("/merchants/{id}/audit/{pass}")
    public R<Void> audit(@PathVariable("id") long id, @PathVariable("pass") boolean pass) {
        service.auditMerchant(id, pass);
        return R.ok();
    }

    @GetMapping("/users")
    public R<List<Map<String, Object>>> users() {
        synchronized (store.lock) {
            return R.ok(List.copyOf(store.users));
        }
    }

    @PostMapping("/users/{id}/toggle")
    public R<Void> toggleUser(@PathVariable("id") long id) {
        service.toggleUser(id);
        return R.ok();
    }

    @GetMapping("/riders")
    public R<List<Map<String, Object>>> riders() {
        synchronized (store.lock) {
            // 给每行补一个「进行中单量」的动态状态
            List<Map<String, Object>> list = store.riders.stream().map(r -> {
                Map<String, Object> row = new LinkedHashMap<>(r);
                long busy = store.deliveries.stream()
                        .filter(d2 -> d2.get("riderId").equals(r.get("id"))
                                && !Boolean.TRUE.equals(d2.get("finished"))).count();
                row.put("statusText", busy > 0 ? "配送中(" + busy + "单)"
                        : (Boolean.TRUE.equals(r.get("enabled")) ? "在线空闲" : "已禁用"));
                row.put("incomeText", ((Long) r.get("incomeFen")) / 100.0 + " 元");
                return row;
            }).toList();
            return R.ok(List.copyOf(list));
        }
    }

    @PostMapping("/riders/{id}/toggle")
    public R<Void> toggleRider(@PathVariable("id") long id) {
        service.toggleRider(id);
        return R.ok();
    }
}
