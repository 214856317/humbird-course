-- =====================================================================
-- V3__store_rider_link.sql — 1B-02 预置：门店绑定商家账号 + 骑手单补 rider_id
-- 注意：ALTER 语句不可重复执行（本脚本只跑一次，非幂等）
-- =====================================================================

-- 1. 门店绑定商家账号（humbird_user.id）：merchant01(9002) 绑定蜂鸟黄焖鸡(8001)
ALTER TABLE humbird_merchant
    ADD COLUMN user_id BIGINT NULL COMMENT '绑定商家账号（humbird_user.id，入驻/登录后绑定）' AFTER merchant_no;

-- 2. 配送单补骑手 ID（抢单时写入，"我的配送/收入"按它隔离）
ALTER TABLE delivery_order
    ADD COLUMN rider_id BIGINT NULL COMMENT '接单骑手（humbird_user.id）' AFTER order_id;

-- 3. 演示绑定：merchant01 → 蜂鸟黄焖鸡（大学城店）
UPDATE humbird_merchant SET user_id = 9002 WHERE id = 8001;
