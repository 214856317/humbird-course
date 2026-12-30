-- =====================================================================
-- V6__fulfillment_db.sql —— 2A-04 骑手服务拆分：delivery_order 迁库
-- 顺序：建库 → 建表（含 uk_order 唯一键，它是抢单乐观锁的靶子，必须随迁）
--      → 存量数据搬入 → 旧库删表。脚本只跑一次，非幂等。
-- 注意：ALTER/DDL 不可重复执行；重复执行会报 "database exists / table exists"。
-- =====================================================================

-- 1. 骑手域独立库
CREATE DATABASE IF NOT EXISTS humbird_fulfillment DEFAULT CHARACTER SET utf8mb4;

-- 2. delivery_order 建表（结构 = 原 humbird.delivery_order，唯一键直接带上）
CREATE TABLE IF NOT EXISTS humbird_fulfillment.delivery_order (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    order_id        BIGINT       NOT NULL COMMENT '关联订单',
    rider_id        BIGINT       NULL COMMENT '接单骑手（humbird_user.id，抢单时写入）',
    rider_name      VARCHAR(32)  NOT NULL DEFAULT '' COMMENT '配送员姓名',
    rider_phone     VARCHAR(16)  NOT NULL DEFAULT '' COMMENT '配送员电话',
    status          TINYINT      NOT NULL DEFAULT 0 COMMENT '0 待接单 1 已接单 2 已取餐 3 配送中 4 已送达 5 已取消',
    pickup_address  VARCHAR(255) NOT NULL DEFAULT '' COMMENT '取餐地址快照（商家）',
    receive_address VARCHAR(255) NOT NULL DEFAULT '' COMMENT '收货地址快照（用户）',
    dispatch_time   DATETIME     NULL COMMENT '接单时间',
    finish_time     DATETIME     NULL COMMENT '送达时间',
    create_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order (order_id),
    KEY idx_rider (rider_id)
) ENGINE = InnoDB COMMENT '配送发货单（骑手域）';

-- 3. 存量数据搬入：一单一条池记录原样平移，ID 保持不变（与订单侧的关联不受影响）
INSERT INTO humbird_fulfillment.delivery_order
    (id, order_id, rider_id, rider_name, rider_phone, status,
     pickup_address, receive_address, dispatch_time, finish_time, create_time, update_time)
SELECT id, order_id, rider_id, rider_name, rider_phone, status,
       pickup_address, receive_address, dispatch_time, finish_time, create_time, update_time
FROM humbird.delivery_order;

-- 4. 行数核对（手工执行确认 COUNT 一致后再删旧表）
SELECT
    (SELECT COUNT(*) FROM humbird.delivery_order)        AS old_count,
    (SELECT COUNT(*) FROM humbird_fulfillment.delivery_order) AS new_count;

-- 5. 旧库删表：数据 owner 正式移交骑手域；单体从此零 rider 表访问
DROP TABLE humbird.delivery_order;
