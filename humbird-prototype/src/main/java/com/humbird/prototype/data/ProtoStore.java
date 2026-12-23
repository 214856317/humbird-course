package com.humbird.prototype.data;

import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 原型专用的「内存数据库」：四端共享的全部可变业务数据都放在这里。
 *
 * <p>教学对照（一张表一个 List/Map，字段名对齐 sql/1A-03/V1__core_tables.sql）：</p>
 * <ul>
 *   <li>merchants  → humbird_merchant（含 audit_status 审核状态）</li>
 *   <li>menus      → product_category + product_spu + product_sku + attr_key/attr_value/sku_attr_relation</li>
 *   <li>carts      → 购物车（真实系统一般放 Redis）</li>
 *   <li>orders     → orders + order_item（含 spu_name/sku_name 快照字段）</li>
 *   <li>orderLogs  → order_state_log（每一次状态流转都留痕）</li>
 *   <li>payRecords → payment_record（uk_pay_no 防重复支付）</li>
 *   <li>deliveries → delivery_order（骑手抢单后生成）</li>
 *   <li>riders     → 骑手表语义（含累计收入，真实系统在结算表里）</li>
 *   <li>users      → humbird_user</li>
 * </ul>
 *
 * <p>简化点（都讲给学生听）：没有持久化、重启即清空；并发用 synchronized 粗粒度互斥，
 * 真实系统要考虑行锁/Redis 分布式锁/乐观锁；金额一律「分」（BIGINT）。</p>
 */
@Component
public class ProtoStore {

    public static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** 演示用的固定身份：超管代持「用户 uesr=1 张三 / 商家=1 黄焖鸡 / 骑手=101 王师傅」三个角色 */
    public static final long DEMO_USER_ID = 1L;
    public static final long DEMO_MERCHANT_ID = 1L;
    public static final long DEMO_RIDER_ID = 101L;

    /** 订单状态（orders.status 语义，10~60 递进，99 取消） */
    public static final int ST_CREATED = 10;     // 待支付
    public static final int ST_PAID = 20;        // 已支付/待接单
    public static final int ST_COOKING = 30;     // 商家已接单/制作中
    public static final int ST_READY = 40;       // 出餐完成/待取餐（进入骑手抢单大厅）
    public static final int ST_DELIVERING = 50;  // 配送中
    public static final int ST_FINISHED = 60;    // 已送达/订单完成
    public static final int ST_CANCELLED = 99;   // 已取消

    public static String statusText(int status) {
        switch (status) {
            case ST_CREATED: return "待支付";
            case ST_PAID: return "待接单";
            case ST_COOKING: return "制作中";
            case ST_READY: return "待取餐";
            case ST_DELIVERING: return "配送中";
            case ST_FINISHED: return "已送达";
            case ST_CANCELLED: return "已取消";
            default: return "未知";
        }
    }

    public final Object lock = new Object();
    public final AtomicLong orderSeq = new AtomicLong(2024000);
    public final AtomicLong deliverySeq = new AtomicLong(0);
    public final AtomicLong paySeq = new AtomicLong(0);

    /* ==================== 商家（humbird_merchant） ==================== */
    public final List<Map<String, Object>> merchants = new ArrayList<>();

    /* ==================== 菜单：merchantId → 分类列表 ==================== */
    public final Map<Long, List<Map<String, Object>>> menus = new LinkedHashMap<>();

    /* ==================== 购物车：userId → 条目 ==================== */
    public final List<Map<String, Object>> cart = new ArrayList<>();

    /* ==================== 订单（orders + order_item） ==================== */
    public final List<Map<String, Object>> orders = new ArrayList<>();

    /* ==================== 订单状态流转日志（order_state_log） ==================== */
    public final List<Map<String, Object>> orderLogs = new ArrayList<>();

    /* ==================== 支付流水（payment_record） ==================== */
    public final List<Map<String, Object>> payRecords = new ArrayList<>();

    /* ==================== 配送单（delivery_order） ==================== */
    public final List<Map<String, Object>> deliveries = new ArrayList<>();

    /* ==================== 骑手 / 用户 ==================== */
    public final List<Map<String, Object>> riders = new ArrayList<>();
    public final List<Map<String, Object>> users = new ArrayList<>();

    /* ==================== 收货地址（humbird_address） ==================== */
    public final List<Map<String, Object>> addresses = new ArrayList<>();

    /* ==================== 初始化种子数据（启动时灌入，等同 SQL 迁移后的初始库） ==================== */
    public ProtoStore() {
        seedMerchants();
        seedMenus();
        seedUsersAndRiders();
        seedAddresses();
        seedOrders();
    }

    private void seedMerchants() {
        merchants.add(merchant(1L, "M20240001", "黄焖鸡米饭·大学城店", 4.8, 3214, 20,
                "山东省济南市历城区大学城商业街 12 号", "营业中", "通过"));
        merchants.add(merchant(2L, "M20240002", "老王麻辣香锅", 4.6, 1876, 30,
                "山东省济南市历下区泉城路 88 号", "营业中", "通过"));
        merchants.add(merchant(3L, "M20240003", "茶百道奶茶铺（高新店）", 4.9, 5620, 0,
                "山东省济南市高新区舜华路 666 号", "营业中", "通过"));
        merchants.add(merchant(4L, "M20240004", "张记肉夹馍", 4.5, 988, 15,
                "山东省济南市市中区经四路 5 号", "营业中", "通过"));
        merchants.add(merchant(5L, "M20240005", "杨国福麻辣烫", 4.4, 2340, 20,
                "山东省济南市槐荫区经十路 220 号", "休息中", "通过"));
        // 两条待审核商家：给运营端审核功能用，通过后用户端立刻可见（教学点：审核状态过滤）
        merchants.add(merchant(6L, "M20240006", "刘姐螺蛳粉", 0, 0, 20,
                "济南市历城区花园路 100 号", "休息中", "待审核"));
        merchants.add(merchant(7L, "M20240007", "肯打鸡炸鸡（洪楼店）", 0, 0, 15,
                "济南市历城区洪家楼南路 9 号", "休息中", "待审核"));
    }

    private Map<String, Object> merchant(Long id, String merchantNo, String storeName, double score,
                                         int monthSales, int minPrice, String address,
                                         String statusText, String auditStatus) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("merchantNo", merchantNo);      // humbird_merchant.merchant_no
        m.put("storeName", storeName);        // humbird_merchant.store_name
        m.put("score", score);
        m.put("monthSales", monthSales);
        m.put("minPrice", minPrice);          // 起送价（元）
        m.put("address", address);
        m.put("statusText", statusText);      // humbird_merchant.status 语义
        m.put("auditStatus", auditStatus);    // humbird_merchant.audit_status：待审核/通过/驳回
        return m;
    }

    private void seedMenus() {
        // 商家 1：黄焖鸡，完整还原「SPU → attr_key/attr_value → SKU」六 SKU 结构
        List<Map<String, Object>> sku1001 = List.of(
                sku(100101L, 1001L, "微辣·小份", 2400, 200, 12, 3120, Map.of("辣度", "微辣", "份量", "小份")),
                sku(100102L, 1001L, "微辣·大份", 2700, 200, 30, 4210, Map.of("辣度", "微辣", "份量", "大份")),
                sku(100103L, 1001L, "中辣·小份", 2400, 200, 0, 5890, Map.of("辣度", "中辣", "份量", "小份")),
                sku(100104L, 1001L, "中辣·大份", 2700, 180, 22, 6732, Map.of("辣度", "中辣", "份量", "大份")),
                sku(100105L, 1001L, "重辣·小份", 2500, 100, 0, 1240, Map.of("辣度", "重辣", "份量", "小份")),
                sku(100106L, 1001L, "重辣·大份", 2800, 100, 5, 863, Map.of("辣度", "重辣", "份量", "大份")));
        menus.put(1L, List.of(
                category(101L, "招牌推荐", List.of(
                        spu(1001L, "秘制黄焖鸡米饭", "精选鸡腿肉，酱香焖制，配米饭",
                                new ArrayList<>(List.of(attrKey(1L, "辣度", new ArrayList<>(List.of(attrValue(11L, "微辣"), attrValue(12L, "中辣"), attrValue(13L, "重辣")))),
                                        attrKey(2L, "份量", new ArrayList<>(List.of(attrValue(21L, "小份"), attrValue(22L, "大份")))))),
                                new ArrayList<>(sku1001), 1),
                        spu(1002L, "黄金鸡块（6 块）", "外酥里嫩，人人爱", List.of(),
                                new ArrayList<>(List.of(sku(100201L, 1002L, "标准份", 1200, 100, 0, 980, Map.of()))), 1))),
                category(102L, "小吃饮品", List.of(
                        spu(1003L, "冰镇酸梅汤 500ml", "解辣神器", List.of(),
                                new ArrayList<>(List.of(sku(100301L, 1003L, "500ml", 600, 150, 0, 2100, Map.of()))), 1))),
                category(103L, "优惠套餐", List.of(
                        spu(1005L, "双人黄焖套餐", "黄焖鸡大份×1 + 酸梅汤×2", List.of(),
                                new ArrayList<>(List.of(sku(100501L, 1005L, "双人套餐", 4900, 50, 2, 320, Map.of()))), 1)))));
        // 其它已审核商家：通用演示菜单（结构相同，证明菜单模型是通用的）
        for (long id = 2L; id <= 5L; id++) {
            menus.put(id, genericMenu(id));
        }
        // 待审核商家：审核通过时才补菜单（auditMerchant 方法里做）
    }

    public List<Map<String, Object>> genericMenu(long merchantId) {
        long base = merchantId * 1000 + 100;
        List<Map<String, Object>> cats = new ArrayList<>();
        cats.add(category(merchantId * 100 + 1L, "热销招牌", new ArrayList<>(List.of(
                spu(base, "招牌单份", "本店招牌，闭眼点", List.of(),
                        new ArrayList<>(List.of(sku(base * 10 + 1, base, "标准份", 2600, 100, 0, 500, Map.of()))), 1)))));
        cats.add(category(merchantId * 100 + 2L, "加料组合", new ArrayList<>(List.of(
                spu(base + 1, "加料组合", "份量自由选",
                        new ArrayList<>(List.of(attrKey(base + 10, "份量", new ArrayList<>(List.of(attrValue(base + 20, "小份"), attrValue(base + 21, "大份")))))),
                        new ArrayList<>(List.of(
                                sku((base + 1) * 10, base + 1, "小份", 2200, 80, 0, 260, Map.of("份量", "小份")),
                                sku((base + 1) * 10 + 1, base + 1, "大份", 2900, 80, 6, 190, Map.of("份量", "大份")))), 1)))));
        return cats;
    }

    /* ==================== 以下为构造 map 的工具方法（读模型字段命名与 15 张表对齐） ==================== */

    public Map<String, Object> category(long id, String name, List<Map<String, Object>> spus) {
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("id", id);
        c.put("name", name);              // product_category.name
        c.put("sort", (int) (id % 100));  // product_category.sort
        c.put("spus", spus);
        return c;
    }

    public Map<String, Object> spu(long id, String name, String desc, List<Map<String, Object>> attrKeys,
                                   List<Map<String, Object>> skus, int status) {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("id", id);
        s.put("name", name);         // product_spu.name
        s.put("description", desc);  // product_spu.description
        s.put("status", status);     // 1 上架 0 下架
        s.put("attrKeys", attrKeys); // attr_key + attr_value 读模型
        s.put("skus", skus);         // product_sku
        return s;
    }

    public Map<String, Object> attrKey(long id, String attrName, List<Map<String, Object>> values) {
        Map<String, Object> k = new LinkedHashMap<>();
        k.put("id", id);
        k.put("attrName", attrName); // attr_key.attr_name
        k.put("values", values);
        return k;
    }

    public Map<String, Object> attrValue(long id, String value) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("id", id);
        v.put("attrValue", value);   // attr_value.attr_value
        return v;
    }

    public Map<String, Object> sku(long id, long spuId, String name, long price, int stock,
                                   int lockedStock, int sales, Map<String, String> attributes) {
        Map<String, Object> k = new LinkedHashMap<>();
        k.put("id", id);
        k.put("spuId", spuId);              // product_sku.spu_id
        k.put("name", name);                // product_sku.name，如「微辣·大份」
        k.put("price", price);              // product_sku.price（分）
        k.put("stock", stock);              // product_sku.stock
        k.put("lockedStock", lockedStock);  // product_sku.locked_stock（下单未支付占用）
        k.put("sales", sales);              // product_sku.sales
        k.put("status", 1);
        k.put("attributes", attributes);    // sku_attr_relation 的读模型：辣度→微辣
        return k;
    }

    private void seedUsersAndRiders() {
        users.add(user(1L, "zhangsan", "张三", "138****0001", true));
        users.add(user(2L, "liming", "李明", "139****0002", true));
        users.add(user(3L, "wangyinuo", "王一诺", "150****0003", false));
        riders.add(rider(101L, "王师傅", "138****6688", true));
        riders.add(rider(102L, "刘大力", "135****3344", true));
        riders.add(rider(103L, "赵小飞", "188****5566", false));
    }

    private Map<String, Object> user(long id, String username, String nickname, String phone, boolean enabled) {
        Map<String, Object> u = new LinkedHashMap<>();
        u.put("id", id);
        u.put("username", username);  // humbird_user.username
        u.put("nickname", nickname);  // humbird_user.nickname
        u.put("phone", phone);
        u.put("enabled", enabled);    // humbird_user.status：1 正常 0 禁用
        return u;
    }

    private Map<String, Object> rider(long id, String riderName, String phone, boolean enabled) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("id", id);
        r.put("riderName", riderName);   // delivery_order.rider_name 语义
        r.put("phone", phone);
        r.put("enabled", enabled);       // 启用/禁用
        r.put("statusText", "在线空闲");  // 演示语义：接单中由配送单动态推导，前端处理
        r.put("completedOrders", 0);     // 累计完成单量（真实系统从 delivery_order 统计）
        r.put("incomeFen", 0L);          // 累计收入（分）（真实系统在结算表）
        return r;
    }

    /** 收货地址（humbird_address）：一个用户多条，is_default 标默认。自增从 100 起，避开种子 id 1~3 */
    public long addrSeq = 100;

    public Map<String, Object> address(long id, long userId, String receiver, String phone,
                                       String tag, String detail, boolean isDefault) {
        Map<String, Object> a = new LinkedHashMap<>();
        a.put("id", id);
        a.put("userId", userId);       // humbird_address.user_id
        a.put("receiver", receiver);   // humbird_address.receiver
        a.put("phone", phone);
        a.put("tag", tag);             // 标签：家 / 公司（真实表常加 tag 列）
        a.put("detail", detail);       // humbird_address.detail
        a.put("isDefault", isDefault); // humbird_address.is_default
        return a;
    }

    private void seedAddresses() {
        addresses.add(address(1L, DEMO_USER_ID, "张三", "138****0001", "家",
                "山东省济南市历城区大学城学生公寓 6 号楼 302", true));
        addresses.add(address(2L, DEMO_USER_ID, "张三", "138****0001", "公司",
                "山东省济南市历城区花园路 200 号 蜂鸟科技园 B 座 12 层", false));
        addresses.add(address(3L, 2L, "李明", "139****0002", "家",
                "大学城学生公寓 3 号楼 501", true));
    }

    /** 预置两条「历史订单」，让各端页面初始不为空（其余订单由演示操作真实产生） */
    private void seedOrders() {
        // 一条已支付待接单：商家端一进来就有活干
        Map<String, Object> o1 = newOrder("HB" + (orderSeq.incrementAndGet()), 1L, "黄焖鸡米饭·大学城店",
                2L, "李明", "大学城学生公寓 3 号楼 501", "多加辣，谢谢");
        o1.put("status", ST_PAID);
        o1.put("statusText", statusText(ST_PAID));
        o1.put("payTime", LocalDateTime.now().minusMinutes(9).format(TS));
        addOrderItem(o1, 1001L, "秘制黄焖鸡米饭", "中辣·大份", 2700, 1);
        o1.put("totalAmount", 2700L);
        o1.put("payAmount", 2700L);
        orders.add(o1);
        // 已支付种子单：库存已实扣（sales +1），不再占 locked_stock

        // 一条配送中：骑手端「进行中配送」有内容
        Map<String, Object> o2 = newOrder("HB" + (orderSeq.incrementAndGet()), 1L, "黄焖鸡米饭·大学城店",
                1L, "张三", "大学城学生公寓 6 号楼 302", "");
        o2.put("status", ST_DELIVERING);
        o2.put("statusText", statusText(ST_DELIVERING));
        o2.put("payTime", LocalDateTime.now().minusMinutes(26).format(TS));
        addOrderItem(o2, 1001L, "秘制黄焖鸡米饭", "微辣·大份", 2700, 1);
        o2.put("totalAmount", 2700L);
        o2.put("payAmount", 2700L);
        orders.add(o2);
        adjustStock(100102L, -1, 0, 1); // 配送中的种子单：同样视为已实扣
        deliveries.add(delivery("D" + (deliverySeq.incrementAndGet()), (String) o2.get("orderNo"),
                1L, "黄焖鸡米饭·大学城店", "山东省济南市历城区大学城商业街 12 号",
                "大学城学生公寓 6 号楼 302", 450, 1.2, 101L, "王师傅", false));
    }

    /** 构造订单骨架（不写 items/金额），字段与 orders 表对齐 */
    public Map<String, Object> newOrder(String orderNo, long merchantId, String storeName,
                                        long userId, String userName, String address, String remark) {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("orderNo", orderNo);              // orders.order_no
        o.put("merchantId", merchantId);
        o.put("storeName", storeName);          // 下单快照：店铺名
        o.put("userId", userId);
        o.put("userName", userName);
        o.put("addressSnapshot", address);      // orders.address_snapshot 快照
        o.put("remark", remark);                // orders.remark
        o.put("status", ST_CREATED);
        o.put("statusText", statusText(ST_CREATED));
        o.put("createTime", LocalDateTime.now().format(TS));
        o.put("payTime", "");
        o.put("items", new ArrayList<Map<String, Object>>());
        o.put("totalAmount", 0L);
        o.put("payAmount", 0L);
        return o;
    }

    /** order_item：注意 spuName/skuName 是下单那刻的快照（1A-03 快照设计的教学点） */
    @SuppressWarnings("unchecked")
    public void addOrderItem(Map<String, Object> order, long skuId, String spuName, String skuName,
                             long price, int qty) {
        Map<String, Object> it = new LinkedHashMap<>();
        it.put("skuId", skuId);
        it.put("spuName", spuName);   // order_item.spu_name 快照
        it.put("skuName", skuName);   // order_item.sku_name 快照
        it.put("price", price);
        it.put("qty", qty);
        it.put("amount", price * qty);
        ((List<Map<String, Object>>) order.get("items")).add(it);
    }

    public Map<String, Object> delivery(String deliveryNo, String orderNo, long merchantId, String storeName,
                                        String pickupAddress, String receiveAddress, long deliveryFee,
                                        double distanceKm, Long riderId, String riderName, boolean finished) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("deliveryNo", deliveryNo);      // delivery_order.delivery_no
        d.put("orderNo", orderNo);
        d.put("merchantId", merchantId);
        d.put("storeName", storeName);
        d.put("pickupAddress", pickupAddress);    // delivery_order.pickup_address
        d.put("receiveAddress", receiveAddress);  // delivery_order.receive_address
        d.put("deliveryFee", deliveryFee);        // 配送费（分）
        d.put("distanceKm", distanceKm);
        d.put("riderId", riderId);
        d.put("riderName", riderName);
        d.put("finished", finished);
        d.put("createTime", LocalDateTime.now().format(TS));
        d.put("finishTime", "");
        return d;
    }

    /* ==================== 常用内存查询（等同最简单的 SQL） ==================== */

    public Map<String, Object> findMerchant(long id) {
        return merchants.stream().filter(m -> ((Number) m.get("id")).longValue() == id).findFirst().orElse(null);
    }

    public Map<String, Object> findSku(long skuId) {
        for (List<Map<String, Object>> cats : menus.values()) {
            for (Map<String, Object> cat : cats) {
                for (Map<String, Object> spu : asSpus(cat.get("spus"))) {
                    for (Map<String, Object> sku : asSkus(spu.get("skus"))) {
                        if (((Number) sku.get("id")).longValue() == skuId) return sku;
                    }
                }
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> findSpuBySkuId(long skuId) {
        for (List<Map<String, Object>> cats : menus.values()) {
            for (Map<String, Object> cat : cats) {
                for (Map<String, Object> spu : asSpus(cat.get("spus"))) {
                    for (Map<String, Object> sku : asSkus(spu.get("skus"))) {
                        if (((Number) sku.get("id")).longValue() == skuId) return spu;
                    }
                }
            }
        }
        return null;
    }

    public Map<String, Object> findOrder(String orderNo) {
        return orders.stream().filter(o -> orderNo.equals(o.get("orderNo"))).findFirst().orElse(null);
    }

    public Map<String, Object> findRider(long id) {
        return riders.stream().filter(r -> ((Number) r.get("id")).longValue() == id).findFirst().orElse(null);
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> asSpus(Object o) { return (List<Map<String, Object>>) o; }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> asSkus(Object o) { return (List<Map<String, Object>>) o; }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> asItems(Object o) { return (List<Map<String, Object>>) o; }

    /**
     * 库存联动（对应 1A-03 讲的 stock / locked_stock 双字段设计）：
     * <ul>
     *   <li>下单（待支付）：stock -= qty，lockedStock += qty（占用但不扣死）</li>
     *   <li>支付成功：lockedStock -= qty，sales += qty（占用转实扣）</li>
     *   <li>取消（仅待支付允许）：stock += qty，lockedStock -= qty（释放占用）</li>
     * </ul>
     * 真实系统这里是一条 UPDATE ... WHERE stock >= qty 的原子扣减 + 乐观锁重试，原型用内存直接改。
     */
    public void adjustStock(long skuId, int stockDelta, int lockedDelta, int salesDelta) {
        Map<String, Object> sku = findSku(skuId);
        if (sku == null) return;
        sku.put("stock", (Integer) sku.get("stock") + stockDelta);
        sku.put("lockedStock", (Integer) sku.get("lockedStock") + lockedDelta);
        sku.put("sales", (Integer) sku.get("sales") + salesDelta);
    }
}
