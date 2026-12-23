package com.humbird.prototype.service;

import com.humbird.common.exception.BusinessException;
import com.humbird.prototype.data.ProtoStore;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.humbird.prototype.data.ProtoStore.ST_CANCELLED;
import static com.humbird.prototype.data.ProtoStore.ST_COOKING;
import static com.humbird.prototype.data.ProtoStore.ST_CREATED;
import static com.humbird.prototype.data.ProtoStore.ST_DELIVERING;
import static com.humbird.prototype.data.ProtoStore.ST_FINISHED;
import static com.humbird.prototype.data.ProtoStore.ST_PAID;
import static com.humbird.prototype.data.ProtoStore.ST_READY;
import static com.humbird.prototype.data.ProtoStore.statusText;
import static com.humbird.prototype.data.ProtoStore.TS;

/**
 * 原型的核心业务层：把「下单 → 支付 → 商家接单 → 出餐 → 骑手抢单 → 送达」这条主链路
 * 的状态机与数据联动集中写在这里，讲课时直接带学生读这一个类。
 *
 * <p>三个刻意保留的教学点：</p>
 * <ol>
 *   <li>状态流转必须校验合法性：只有「上一状态正确」才能流转，否则视为脏数据/越权操作，
 *       抛业务异常（真实系统靠数据库乐观锁 UPDATE ... WHERE status=期望值 保证并发安全）；</li>
 *   <li>每次流转写一条 order_state_log，出问题能回放整个订单生命周期；</li>
 *   <li>库存三段联动：下单锁定、支付实扣、取消释放（见 ProtoStore.adjustStock）。</li>
 * </ol>
 */
@Service
public class ProtoService {

    /** 业务异常统一码：原型内所有业务规则不满足都用它（真实系统按错误码表细分） */
    public static final int BIZ_ERR = 3001;

    private final ProtoStore store;

    public ProtoService(ProtoStore store) {
        this.store = store;
    }

    /* ==================== 用户端：购物车 → 下单 → 支付/取消 ==================== */

    /** 下单：把当前购物车整体转成一张订单（真实系统会拆单、算优惠，原型一单一店全结） */
    public Map<String, Object> checkout(long userId, String address, String remark) {
        synchronized (store.lock) {
            if (address == null || address.isBlank()) {
                throw new BusinessException(BIZ_ERR, "请填写收货地址");
            }
            if (store.cart.isEmpty()) {
                throw new BusinessException(BIZ_ERR, "购物车是空的，先去挑点吃的吧");
            }
            long merchantId = (Long) store.cart.get(0).get("merchantId");
            Map<String, Object> merchant = store.findMerchant(merchantId);
            Map<String, Object> order = store.newOrder(
                    "HB" + store.orderSeq.incrementAndGet(),
                    merchantId, (String) merchant.get("storeName"),
                    userId, "张三", address, remark == null ? "" : remark);
            long total = 0L;
            for (Map<String, Object> item : store.cart) {
                long skuId = (Long) item.get("skuId");
                int qty = (Integer) item.get("qty");
                store.addOrderItem(order, skuId, (String) item.get("spuName"),
                        (String) item.get("skuName"), (Long) item.get("price"), qty);
                // 库存第一步：锁定（locked_stock +qty，stock -qty）；支付成功才转实扣
                store.adjustStock(skuId, -qty, qty, 0);
                total += (Long) item.get("price") * qty;
            }
            order.put("totalAmount", total);
            order.put("payAmount", total); // 演示：无优惠，总额=实付（真实系统这里算券/满减）
            store.orders.add(order);
            log(order, null, ST_CREATED, "创建订单，锁定库存");
            store.cart.clear(); // 下单即清空购物车
            return order;
        }
    }

    /** 模拟支付：待支付 → 已支付（写 payment_record，uk_pay_no 语义：一次支付只生成一条流水） */
    public Map<String, Object> pay(String orderNo) {
        synchronized (store.lock) {
            Map<String, Object> order = mustOrder(orderNo);
            transition(order, ST_CREATED, ST_PAID, "模拟支付成功");
            // 库存第二步：锁定转实扣，销量 +qty
            for (Map<String, Object> item : store.asItems(order.get("items"))) {
                store.adjustStock((Long) item.get("skuId"), 0, -(Integer) item.get("qty"), (Integer) item.get("qty"));
            }
            String payNo = "PAY" + String.format("%08d", store.paySeq.incrementAndGet());
            Map<String, Object> pay = new LinkedHashMap<>();
            pay.put("payNo", payNo);                  // payment_record.pay_no（唯一键）
            pay.put("orderNo", orderNo);
            pay.put("amount", order.get("payAmount"));
            pay.put("channel", "模拟网关");
            pay.put("statusText", "已支付");
            pay.put("createTime", now());
            store.payRecords.add(pay);
            order.put("payTime", now());
            return pay;
        }
    }

    /** 取消订单：只允许「待支付」取消并释放锁定库存（已支付要走售后退款，B 阶段讲） */
    public void cancel(String orderNo) {
        synchronized (store.lock) {
            Map<String, Object> order = mustOrder(orderNo);
            if ((Integer) order.get("status") != ST_CREATED) {
                throw new BusinessException(BIZ_ERR, "仅「待支付」订单可直接取消；已支付订单请走售后流程");
            }
            for (Map<String, Object> item : store.asItems(order.get("items"))) {
                store.adjustStock((Long) item.get("skuId"), (Integer) item.get("qty"), -(Integer) item.get("qty"), 0);
            }
            transition(order, ST_CREATED, ST_CANCELLED, "用户取消，释放锁定库存");
        }
    }

    /* ==================== 商家端：接单 → 出餐；新增 SPU / SKU ==================== */

    /** 商家接单：待接单 → 制作中 */
    public void accept(String orderNo) {
        synchronized (store.lock) {
            transition(mustOrder(orderNo), ST_PAID, ST_COOKING, "商家接单");
        }
    }

    /** 商家出餐完成：制作中 → 待取餐（订单进入骑手抢单大厅） */
    public void ready(String orderNo) {
        synchronized (store.lock) {
            transition(mustOrder(orderNo), ST_COOKING, ST_READY, "商家出餐完成，进入抢单大厅");
        }
    }

    /**
     * 商家新增 SPU：只挂「主体信息 + 分类」，SKU 由下一接口单独添加——
     * 这正是「SPU 是标准、SKU 是销售单元」的落地：先有商品，再有可卖的具体规格。
     */
    public Map<String, Object> addSpu(long merchantId, String categoryName, String name, String description) {
        synchronized (store.lock) {
            if (name == null || name.isBlank()) throw new BusinessException(BIZ_ERR, "SPU 名称必填");
            List<Map<String, Object>> cats = store.menus.computeIfAbsent(merchantId, k -> new ArrayList<>());
            Map<String, Object> cat = cats.stream()
                    .filter(c -> c.get("name").equals(categoryName)).findFirst().orElse(null);
            if (cat == null) {
                cat = store.category(System.currentTimeMillis(), categoryName, new ArrayList<>());
                cats.add(cat);
            }
            Map<String, Object> spu = store.spu(System.currentTimeMillis(), name,
                    description == null ? "" : description, new ArrayList<>(), new ArrayList<>(), 1);
            store.asSpus(cat.get("spus")).add(spu);
            return spu;
        }
    }

    /**
     * 商家为 SPU 添加 SKU：若属性键/值是新的，先落 attr_key/attr_value（原型直接内联创建），
     * 再生成 SKU 并通过 attributes 记录 sku_attr_relation 组合——前端选「微辣+大份」
     * 能定位到这个 SKU，靠的就是这条组合关系。
     */
    public Map<String, Object> addSku(long merchantId, long spuId, String name, long price,
                                      int stock, Map<String, String> attrs) {
        synchronized (store.lock) {
            Map<String, Object> spu = findSpu(merchantId, spuId);
            if (spu == null) throw new BusinessException(BIZ_ERR, "SPU 不存在");
            if (name == null || name.isBlank()) throw new BusinessException(BIZ_ERR, "SKU 名称必填");
            if (price <= 0) throw new BusinessException(BIZ_ERR, "价格必须大于 0");

            // 1) 属性键值入库（attr_key / attr_value）：已有同名键就复用，没有就建
            List<Map<String, Object>> realKeys = castList(spu.get("attrKeys"));
            if (attrs != null) {
                for (Map.Entry<String, String> e : attrs.entrySet()) {
                    Map<String, Object> key = realKeys.stream()
                            .filter(k -> k.get("attrName").equals(e.getKey())).findFirst().orElse(null);
                    if (key == null) {
                        key = store.attrKey(System.currentTimeMillis() + realKeys.size(), e.getKey(), new ArrayList<>());
                        realKeys.add(key);
                    }
                    List<Map<String, Object>> values = castList(key.get("values"));
                    boolean exists = values.stream().anyMatch(v -> v.get("attrValue").equals(e.getValue()));
                    if (!exists) {
                        values.add(store.attrValue(System.currentTimeMillis() + values.size(), e.getValue()));
                    }
                }
            }

            // 2) 生成 SKU，attributes 即 sku_attr_relation 的读模型（辣度→微辣 + 份量→大份）
            Map<String, Object> sku = store.sku(System.currentTimeMillis() + realKeys.size(), spuId,
                    name, price, stock, 0, 0, attrs == null ? Map.of() : Map.copyOf(attrs));
            store.asSkus(spu.get("skus")).add(sku);
            return sku;
        }
    }

    /* ==================== 骑手端：抢单 → 送达 → 收入 ==================== */

    /** 骑手抢单：待取餐 → 配送中，并生成配送单 delivery_order */
    public Map<String, Object> grab(String orderNo, long riderId) {
        synchronized (store.lock) {
            Map<String, Object> order = mustOrder(orderNo);
            // 真实高并发抢单靠 Redis setnx / 数据库唯一键防止一单多抢；原型单线程演示，先查后抢
            boolean grabbed = store.deliveries.stream()
                    .anyMatch(d -> orderNo.equals(d.get("orderNo")) && !Boolean.TRUE.equals(d.get("finished")));
            if (grabbed) throw new BusinessException(BIZ_ERR, "手慢了，这单已被其他骑手抢走");
            transition(order, ST_READY, ST_DELIVERING, "骑手抢单：" + store.findRider(riderId).get("riderName"));
            Map<String, Object> merchant = store.findMerchant((Long) order.get("merchantId"));
            Map<String, Object> d = store.delivery("D" + store.deliverySeq.incrementAndGet(), orderNo,
                    (Long) order.get("merchantId"), (String) order.get("storeName"),
                    (String) merchant.get("address"), (String) order.get("addressSnapshot"),
                    400 + (orderNo.hashCode() & 0x7F) % 150, // 演示配送费 4~5.5 元
                    0.5 + (orderNo.hashCode() & 0x7) * 0.3,
                    riderId, (String) store.findRider(riderId).get("riderName"), false);
            store.deliveries.add(d);
            return d;
        }
    }

    /** 确认送达：配送中 → 已送达（订单完成），骑手累计收入与单量 */
    public void finishDelivery(String deliveryNo, long riderId) {
        synchronized (store.lock) {
            Map<String, Object> d = store.deliveries.stream()
                    .filter(x -> deliveryNo.equals(x.get("deliveryNo"))).findFirst().orElse(null);
            if (d == null) throw new BusinessException(BIZ_ERR, "配送单不存在");
            if (Boolean.TRUE.equals(d.get("finished"))) throw new BusinessException(BIZ_ERR, "该单已送达，勿重复操作");
            Map<String, Object> order = mustOrder((String) d.get("orderNo"));
            transition(order, ST_DELIVERING, ST_FINISHED, "骑手确认送达");
            d.put("finished", true);
            d.put("finishTime", now());
            Map<String, Object> rider = store.findRider(riderId);
            rider.put("completedOrders", (Integer) rider.get("completedOrders") + 1);
            rider.put("incomeFen", (Long) rider.get("incomeFen") + (Long) d.get("deliveryFee"));
        }
    }

    /* ==================== 平台运营：商家审核 / 用户与骑手启停 ==================== */

    /** 商家审核：通过 → 营业中并出现在用户端；驳回 → 用户端不可见（audit_status 过滤的教学点） */
    public void auditMerchant(long merchantId, boolean pass) {
        synchronized (store.lock) {
            Map<String, Object> m = store.findMerchant(merchantId);
            if (m == null) throw new BusinessException(BIZ_ERR, "商家不存在");
            if (!"待审核".equals(m.get("auditStatus"))) throw new BusinessException(BIZ_ERR, "该商家已审核过");
            m.put("auditStatus", pass ? "通过" : "驳回");
            if (pass) {
                m.put("statusText", "营业中");
                // 审核通过补一份通用演示菜单，用户端立即可点
                store.menus.computeIfAbsent(merchantId,
                        k -> new ArrayList<>(store.genericMenu(merchantId)));
            }
        }
    }

    public void toggleUser(long userId) {
        synchronized (store.lock) {
            Map<String, Object> u = store.users.stream()
                    .filter(x -> ((Number) x.get("id")).longValue() == userId).findFirst().orElse(null);
            if (u == null) throw new BusinessException(BIZ_ERR, "用户不存在");
            u.put("enabled", !Boolean.TRUE.equals(u.get("enabled")));
        }
    }

    public void toggleRider(long riderId) {
        synchronized (store.lock) {
            Map<String, Object> r = store.findRider(riderId);
            if (r == null) throw new BusinessException(BIZ_ERR, "骑手不存在");
            r.put("enabled", !Boolean.TRUE.equals(r.get("enabled")));
        }
    }

    /* ==================== 内部工具 ==================== */

    /** 订单状态机校验：from 状态不符即非法流转（真实系统用 UPDATE ... WHERE status=? 的乐观锁） */
    private void transition(Map<String, Object> order, int expectFrom, int to, String action) {
        int cur = (Integer) order.get("status");
        if (cur != expectFrom) {
            throw new BusinessException(BIZ_ERR,
                    "非法流转：订单当前为「" + statusText(cur) + "」，该操作要求「" + statusText(expectFrom) + "」");
        }
        order.put("status", to);
        order.put("statusText", statusText(to));
        log(order, cur, to, action);
    }

    /** 写 order_state_log：谁在什么时候把订单从什么状态推到什么状态，全程留痕 */
    private void log(Map<String, Object> order, Integer from, int to, String action) {
        Map<String, Object> lg = new LinkedHashMap<>();
        lg.put("orderNo", order.get("orderNo"));   // order_state_log.order_no
        lg.put("fromStatus", from);
        lg.put("toStatus", to);
        lg.put("action", action);
        lg.put("remark", "");
        lg.put("createTime", now());
        store.orderLogs.add(lg);
    }

    private Map<String, Object> mustOrder(String orderNo) {
        Map<String, Object> o = store.findOrder(orderNo);
        if (o == null) throw new BusinessException(BIZ_ERR, "订单不存在：" + orderNo);
        return o;
    }

    private Map<String, Object> findSpu(long merchantId, long spuId) {
        List<Map<String, Object>> cats = store.menus.get(merchantId);
        if (cats == null) return null;
        for (Map<String, Object> cat : cats) {
            for (Map<String, Object> spu : store.asSpus(cat.get("spus"))) {
                if (((Number) spu.get("id")).longValue() == spuId) return spu;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> castList(Object o) { return (List<Map<String, Object>>) o; }

    private String now() {
        return LocalDateTime.now().format(TS);
    }
}
