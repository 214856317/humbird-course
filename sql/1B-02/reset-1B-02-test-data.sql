-- =====================================================================
-- reset-1B-02-test-data.sql — 清理全链路联调产生的订单测试数据（2026-12-02）
-- 用途：联调完成后把订单链路归零，回到 1B-02 课前态；商品/门店/规格数据保留
-- 范围：orders / order_item / order_state_log / delivery_order / payment_record 全清
--       inventory.locked_stock 归零；月售 sales 恢复种子值
-- 可选段：删除联调临时账号 testpay01 及其地址（不需要就整段注释）
-- 幂等：DELETE/TRUNCATE 可重复执行
-- =====================================================================

-- 1. 订单链路五张表全清（测试环境直接清空；顺序：先明细后主表，规避外键约束）
DELETE FROM order_state_log;
DELETE FROM order_item;
DELETE FROM delivery_order;
DELETE FROM payment_record;
DELETE FROM orders;

-- 2. SKU 库存占用归零（下单锁定的 locked_stock 随订单删除一并释放；库存表 inventory 归订单域，ADR-06）
UPDATE inventory SET locked_stock = 0;

-- 3. 月售 sales 恢复种子值（下单成功会累加 sales，联调后回位）
UPDATE product_sku SET sales = 321 WHERE id = 8301;
UPDATE product_sku SET sales = 254 WHERE id = 8302;
UPDATE product_sku SET sales = 98  WHERE id = 8303;
UPDATE product_sku SET sales = 121 WHERE id = 8304;
UPDATE product_sku SET sales = 400 WHERE id = 8305;
UPDATE product_sku SET sales = 533 WHERE id = 8306;
UPDATE product_sku SET sales = 412 WHERE id = 8307;
UPDATE product_sku SET sales = 66  WHERE id = 8308;
UPDATE product_sku SET sales = 30  WHERE id = 8309;
UPDATE product_sku SET sales = 187 WHERE id = 8310;
UPDATE product_sku SET sales = 93  WHERE id = 8311;
UPDATE product_sku SET sales = 145 WHERE id = 8312;
UPDATE product_sku SET sales = 76  WHERE id = 8313;
UPDATE product_sku SET sales = 54  WHERE id = 8314;

-- 4. 可选：删除联调临时账号（不注释则连同其地址一并删除）
DELETE FROM humbird_address WHERE user_id IN (SELECT id FROM humbird_user WHERE username = 'testpay01');
DELETE FROM humbird_user_role WHERE user_id IN (SELECT id FROM humbird_user WHERE username = 'testpay01');
DELETE FROM humbird_user WHERE username = 'testpay01';

-- =====================================================================
-- 执行方式（和种子脚本同款，cmd 重定向保中文）：
-- cmd /c "docker exec -i humbird-mysql mysql -uroot -proot123 --default-character-set=utf8mb4 humbird < D:\Course\humbird-course\sql\1B-02\reset-1B-02-test-data.sql"
-- 注意：浏览器 localStorage 里的购物车不在库里，前端"购物车"页手工清空即可
-- =====================================================================
