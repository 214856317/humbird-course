-- =====================================================================
-- reset-1B-05-test-data.sql — 1B-05 课后/重演重置脚本（幂等，可重复执行）
-- 作用：清空订单链路测试数据 + 重置并发演示 SKU 的库存基准
-- 依据：学员实操手册 §准备·第 1 步
-- 注意：只删测试订单（user_id IN (1001, 9002) 的演示账号），不动其他数据
-- =====================================================================

-- 1. 清订单链路（明细/状态流水/支付记录按外键语义先删，再删主表）
DELETE FROM order_item      WHERE order_id IN (SELECT id FROM orders WHERE user_id IN (1001, 9002));
DELETE FROM order_state_log WHERE order_id IN (SELECT id FROM orders WHERE user_id IN (1001, 9002));
DELETE FROM payment_record  WHERE order_id IN (SELECT id FROM orders WHERE user_id IN (1001, 9002));
DELETE FROM orders          WHERE user_id IN (1001, 9002);

-- 2. 锁定库存归零（所有 SKU；sales 保留种子值，本课不回滚销量口径）
UPDATE product_sku SET locked_stock = 0;

-- 3. 重置并发演示 SKU：8301 黄焖鸡米饭·微辣·小份 → 库存 2（对账基准数字）
UPDATE product_sku SET stock = 2, sales = 0 WHERE id = 8301;

-- 4. 演示账号 merchant01(9002) 的专属收货地址（7001 属于 zhangsan，归属校验会拦）
INSERT IGNORE INTO humbird_address
    (id, user_id, receiver, phone, province, city, detail, is_default) VALUES
    (7002, 9002, '蜂老板', '13900000002', '福建省', '厦门市', '大学城商业街 3 号 2 层', 1);

-- 5. 验收：应看到 stock=2, locked_stock=0, sales=0, 可售=2
-- SELECT id, stock, locked_stock, stock - locked_stock AS 可售, sales FROM product_sku WHERE id = 8301;
