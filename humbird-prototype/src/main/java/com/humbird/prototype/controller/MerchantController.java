package com.humbird.prototype.controller;

import com.humbird.common.result.R;
import com.humbird.prototype.data.ProtoStore;
import com.humbird.prototype.service.ProtoService;
import lombok.Data;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 商家端接口：订单看板 / 接单出餐 / 商品上架（新增 SPU、SKU）。
 * <p>演示身份固定为 ProtoStore.DEMO_MERCHANT_ID（商家 1：黄焖鸡米饭·大学城店）。</p>
 */
@RestController
@RequestMapping("/api/proto/merchant")
public class MerchantController {

    private final ProtoStore store;
    private final ProtoService service;

    public MerchantController(ProtoStore store, ProtoService service) {
        this.store = store;
        this.service = service;
    }

    /** 看板数字全部实时计算——内存库即数据库，真实系统这些是聚合查询/数仓 */
    @GetMapping("/dashboard")
    public R<Map<String, Object>> dashboard() {
        synchronized (store.lock) {
            long mid = ProtoStore.DEMO_MERCHANT_ID;
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("pendingAccept", store.orders.stream().filter(o ->
                    ((Number) o.get("merchantId")).longValue() == mid
                            && (Integer) o.get("status") == ProtoStore.ST_PAID).count());
            d.put("cooking", store.orders.stream().filter(o ->
                    ((Number) o.get("merchantId")).longValue() == mid
                            && (Integer) o.get("status") == ProtoStore.ST_COOKING).count());
            d.put("delivering", store.orders.stream().filter(o ->
                    ((Number) o.get("merchantId")).longValue() == mid
                            && (Integer) o.get("status") == ProtoStore.ST_DELIVERING).count());
            d.put("todayAmount", store.orders.stream()
                    .filter(o -> ((Number) o.get("merchantId")).longValue() == mid
                            && (Integer) o.get("status") >= ProtoStore.ST_PAID
                            && (Integer) o.get("status") != ProtoStore.ST_CANCELLED)
                    .mapToLong(o -> (Long) o.get("payAmount")).sum());
            return R.ok(d);
        }
    }

    /** 本店订单：按创建时间倒序，前端按 statusText 分组展示 */
    @GetMapping("/orders")
    public R<List<Map<String, Object>>> orders() {
        synchronized (store.lock) {
            return R.ok(store.orders.stream()
                    .filter(o -> ((Number) o.get("merchantId")).longValue() == ProtoStore.DEMO_MERCHANT_ID)
                    .toList());
        }
    }

    @PostMapping("/orders/{orderNo}/accept")
    public R<Void> accept(@PathVariable("orderNo") String orderNo) {
        service.accept(orderNo);
        return R.ok();
    }

    @PostMapping("/orders/{orderNo}/ready")
    public R<Void> ready(@PathVariable("orderNo") String orderNo) {
        service.ready(orderNo);
        return R.ok();
    }

    /* ==================== 商品上架 ==================== */

    /** 本店菜单（含 SPU/SKU/规格/价格/库存），商家端管理页与用户端读的是同一份数据 */
    @GetMapping("/menu")
    public R<Map<String, Object>> menu() {
        synchronized (store.lock) {
            Map<String, Object> root = new LinkedHashMap<>();
            root.put("merchantId", ProtoStore.DEMO_MERCHANT_ID);
            root.put("categories", store.menus.getOrDefault(ProtoStore.DEMO_MERCHANT_ID, List.of()));
            return R.ok(root);
        }
    }

    @Data
    public static class AddSpuBody {
        private String categoryName;
        private String name;
        private String description;
    }

    @PostMapping("/spus")
    public R<Map<String, Object>> addSpu(@RequestBody AddSpuBody body) {
        return R.ok(service.addSpu(ProtoStore.DEMO_MERCHANT_ID,
                body.getCategoryName() == null || body.getCategoryName().isBlank()
                        ? "默认分类" : body.getCategoryName(),
                body.getName(), body.getDescription()));
    }

    @Data
    public static class AddSkuBody {
        private Long spuId;
        private String name;
        private Long priceFen;          // 前端输入元，×100 存分（金额存分的教学点）
        private Integer stock;
        private Map<String, String> attrs;  // {辣度:微辣, 份量:大份} → attr_key/attr_value/sku_attr_relation
    }

    @PostMapping("/skus")
    public R<Map<String, Object>> addSku(@RequestBody AddSkuBody body) {
        if (body.getPriceFen() == null) body.setPriceFen(0L);
        return R.ok(service.addSku(ProtoStore.DEMO_MERCHANT_ID,
                body.getSpuId(), body.getName(), body.getPriceFen(),
                body.getStock() == null ? 0 : body.getStock(), body.getAttrs()));
    }
}
