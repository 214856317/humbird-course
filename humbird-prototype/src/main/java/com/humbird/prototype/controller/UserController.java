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

import java.util.List;
import java.util.Map;

/**
 * 用户端接口：商家浏览 / 店铺菜单 / 购物车 / 下单支付 / 我的订单。
 * <p>演示身份固定为 ProtoStore.DEMO_USER_ID（张三）——真实系统从登录态取当前用户。</p>
 */
@RestController
@RequestMapping("/api/proto/user")
public class UserController {

    private final ProtoStore store;
    private final ProtoService service;

    public UserController(ProtoStore store, ProtoService service) {
        this.store = store;
        this.service = service;
    }

    /** 商家列表：只返回审核「通过」的商家——audit_status 过滤是审核闭环的最后一环 */
    @GetMapping("/merchants")
    public R<List<Map<String, Object>>> merchants() {
        synchronized (store.lock) {
            return R.ok(store.merchants.stream()
                    .filter(m -> "通过".equals(m.get("auditStatus"))).toList());
        }
    }

    @GetMapping("/merchants/{id}/menu")
    public R<Map<String, Object>> menu(@PathVariable("id") long id) {
        synchronized (store.lock) {
            Map<String, Object> root = new java.util.LinkedHashMap<>();
            root.put("merchantId", id);
            root.put("categories", store.menus.getOrDefault(id, List.of()));
            return R.ok(root);
        }
    }

    /* ==================== 购物车 ==================== */

    @Data
    public static class AddCartBody {
        private Long skuId;
        private Integer qty;
    }

    @Data
    public static class ChangeCartBody {
        private Long skuId;
        private Integer delta;   // +1 / -1，减到 0 移除
    }

    @GetMapping("/cart")
    public R<List<Map<String, Object>>> cart() {
        synchronized (store.lock) {
            return R.ok(store.cart);
        }
    }

    /** 加购：按 SKU 维度累加数量（同一规格合并，不同规格分开两行——和美团一致） */
    @PostMapping("/cart")
    public R<Void> addCart(@RequestBody AddCartBody body) {
        synchronized (store.lock) {
            Map<String, Object> sku = store.findSku(body.getSkuId());
            if (sku == null) return R.fail(ProtoService.BIZ_ERR, "SKU 不存在");
            Map<String, Object> spu = store.findSpuBySkuId(body.getSkuId());
            long merchantId = findMerchantIdOf(sku);
            int qty = body.getQty() == null || body.getQty() < 1 ? 1 : body.getQty();
            Map<String, Object> exist = store.cart.stream()
                    .filter(i -> ((Long) i.get("skuId")).equals(body.getSkuId())).findFirst().orElse(null);
            if (exist != null) {
                exist.put("qty", (Integer) exist.get("qty") + qty);
            } else {
                Map<String, Object> item = new java.util.LinkedHashMap<>();
                item.put("skuId", body.getSkuId());
                item.put("merchantId", merchantId);
                item.put("spuId", spu.get("id"));
                item.put("spuName", spu.get("name"));  // 快照语义：加购那一刻的名字
                item.put("skuName", sku.get("name"));
                item.put("price", sku.get("price"));
                item.put("qty", qty);
                store.cart.add(item);
            }
            return R.ok();
        }
    }

    private long findMerchantIdOf(Map<String, Object> sku) {
        for (Map.Entry<Long, List<Map<String, Object>>> e : store.menus.entrySet()) {
            for (Map<String, Object> cat : e.getValue()) {
                for (Map<String, Object> spu : store.asSpus(cat.get("spus"))) {
                    for (Map<String, Object> k : store.asSkus(spu.get("skus"))) {
                        if (k.get("id").equals(sku.get("id"))) return e.getKey();
                    }
                }
            }
        }
        return ProtoStore.DEMO_MERCHANT_ID;
    }

    @PostMapping("/cart/change")
    public R<Void> changeCart(@RequestBody ChangeCartBody body) {
        synchronized (store.lock) {
            store.cart.removeIf(i -> {
                if (((Long) i.get("skuId")).equals(body.getSkuId())) {
                    int newQty = (Integer) i.get("qty") + (body.getDelta() == null ? 0 : body.getDelta());
                    if (newQty <= 0) return true;   // 减到 0 移除
                    i.put("qty", newQty);
                }
                return false;
            });
            return R.ok();
        }
    }

    /* ==================== 收货地址（humbird_address） ==================== */

    @Data
    public static class AddressBody {
        private String receiver;
        private String phone;
        private String tag;
        private String detail;
    }

    /** 我的地址列表：只看自己的（外键 user_id 过滤） */
    @GetMapping("/addresses")
    public R<List<Map<String, Object>>> addresses() {
        synchronized (store.lock) {
            return R.ok(store.addresses.stream()
                    .filter(a -> ((Number) a.get("userId")).longValue() == ProtoStore.DEMO_USER_ID)
                    .toList());
        }
    }

    @PostMapping("/addresses")
    public R<Void> addAddress(@RequestBody AddressBody body) {
        synchronized (store.lock) {
            if (body.getReceiver() == null || body.getDetail() == null
                    || body.getReceiver().isBlank() || body.getDetail().isBlank()) {
                return R.fail(ProtoService.BIZ_ERR, "收货人和详细地址不能为空");
            }
            long id = ++store.addrSeq;
            store.addresses.add(store.address(id, ProtoStore.DEMO_USER_ID,
                    body.getReceiver().trim(), body.getPhone() == null ? "" : body.getPhone().trim(),
                    body.getTag() == null || body.getTag().isBlank() ? "家" : body.getTag().trim(),
                    body.getDetail().trim(), false));
            return R.ok();
        }
    }

    @PostMapping("/addresses/{id}/default")
    public R<Void> defaultAddress(@PathVariable("id") long id) {
        synchronized (store.lock) {
            // 只动自己的地址行——别的用户的 is_default 不受影响（作用域正确的 UPDATE）
            for (Map<String, Object> a : store.addresses) {
                if (((Number) a.get("userId")).longValue() != ProtoStore.DEMO_USER_ID) continue;
                a.put("isDefault", ((Number) a.get("id")).longValue() == id);
            }
            return R.ok();
        }
    }

    @PostMapping("/addresses/{id}/delete")
    public R<Void> deleteAddress(@PathVariable("id") long id) {
        synchronized (store.lock) {
            store.addresses.removeIf(a -> ((Number) a.get("id")).longValue() == id
                    && ((Number) a.get("userId")).longValue() == ProtoStore.DEMO_USER_ID);
            return R.ok();
        }
    }

    /* ==================== 下单 / 支付 / 取消 ==================== */

    @Data
    public static class CheckoutBody {
        private String address;
        private String remark;
    }

    /** 结算下单：购物车 → orders（含快照、锁定库存、order_state_log 首条记录） */
    @PostMapping("/orders")
    public R<Map<String, Object>> checkout(@RequestBody CheckoutBody body) {
        return R.ok(service.checkout(ProtoStore.DEMO_USER_ID, body.getAddress(), body.getRemark()));
    }

    @PostMapping("/orders/{orderNo}/pay")
    public R<Map<String, Object>> pay(@PathVariable("orderNo") String orderNo) {
        return R.ok(service.pay(orderNo));
    }

    @PostMapping("/orders/{orderNo}/cancel")
    public R<Void> cancel(@PathVariable("orderNo") String orderNo) {
        service.cancel(orderNo);
        return R.ok();
    }

    /** 我的订单：只看自己的，倒序（新单在前） */
    @GetMapping("/orders")
    public R<List<Map<String, Object>>> orders() {
        synchronized (store.lock) {
            List<Map<String, Object>> mine = store.orders.stream()
                    .filter(o -> ((Number) o.get("userId")).longValue() == ProtoStore.DEMO_USER_ID)
                    .toList();
            return R.ok(List.copyOf(mine));
        }
    }
}
