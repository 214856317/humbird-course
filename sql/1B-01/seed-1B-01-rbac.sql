-- =====================================================================
-- seed-1B-02.sql — 1B-02 课堂演示数据：三个带角色的演示账号
-- 密码统一 pass1234（BCrypt cost 10）；id 固定便于授课定位
-- 幂等：INSERT IGNORE，可重复执行
-- =====================================================================

INSERT IGNORE INTO humbird_user
    (id, username, password, nickname, phone, status) VALUES
    (9001, 'admin',      '$2a$10$xy3jwMWChWfMHOdsPrUj/.xDvbcNBKY3rqTEGn608Q.seatjvbPAi', '平台运营小蜂', '13900000001', 1),
    (9002, 'merchant01', '$2a$10$xy3jwMWChWfMHOdsPrUj/.xDvbcNBKY3rqTEGn608Q.seatjvbPAi', '商家老板蜂',   '13900000002', 1),
    (9003, 'rider01',    '$2a$10$xy3jwMWChWfMHOdsPrUj/.xDvbcNBKY3rqTEGn608Q.seatjvbPAi', '骑手小蜂',     '13900000003', 1);

-- 授角色：merchant/rider 同时保留 user 角色（商家骑手也要用 App 个人侧功能）
-- 存量用户 zhangsan(1001) 也补授 user 角色，保证 1B-01 老数据在权限模型下仍可用
INSERT IGNORE INTO humbird_user_role (user_id, role_id) VALUES
    (1001, 1),
    (9001, 4),                -- admin     → 平台运营
    (9002, 1), (9002, 2),     -- merchant01 → 用户 + 商家
    (9003, 1), (9003, 3);     -- rider01    → 用户 + 骑手
