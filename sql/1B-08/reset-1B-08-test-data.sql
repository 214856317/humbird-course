-- =====================================================================
-- reset-1B-08-test-data.sql — 1B-08 串测重置（课前执行）
-- 幂等：INSERT IGNORE / 全部语句可重复执行
-- =====================================================================

-- ① 第二个骑手账号（并发抢单演示要两个 rider）：密码同种子数据 pass1234（BCrypt 同款哈希）
INSERT IGNORE INTO humbird_user
    (id, username, password, nickname, phone, status) VALUES
    (9004, 'rider02', '$2a$10$xy3jwMWChWfMHOdsPrUj/.xDvbcNBKY3rqTEGn608Q.seatjvbPAi', '骑手小蜂二号', '13900000004', 1);
INSERT IGNORE INTO humbird_user_role (user_id, role_id) VALUES
    (9004, 1), (9004, 3);   -- rider02 → 用户 + 骑手

-- ② 测试订单归位（订单 1 归 test110/用户账号，按库实际调整）
DELETE FROM delivery_order WHERE order_id = 1;
UPDATE orders SET status = 0, pay_time = NULL WHERE id = 1;
DELETE FROM order_state_log WHERE order_id = 1;
DELETE FROM payment_record WHERE order_no = (SELECT order_no FROM orders WHERE id = 1);

-- ③ 库存基线核对（退款回滚后 locked_stock 应回升到基线；库存表 inventory 归订单域，ADR-06）
SELECT i.sku_id, p.name, i.stock, i.locked_stock, i.stock - i.locked_stock AS available, p.sales
FROM inventory i JOIN product_sku p ON p.id = i.sku_id
WHERE i.sku_id = (SELECT sku_id FROM order_item WHERE order_id = 1);
