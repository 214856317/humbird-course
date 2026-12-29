-- V5 · ADR-06 库存归属落地：库存从 product_sku 拆出，落订单域独立表 inventory
-- 决策见 docs/微服务拆分方案.md §2.2：locked_stock 的生命周期与订单状态机绑死
-- （下单锁定、取消/关单/退款释放），把库存放进订单库，四个跨域写事务全部降为订单域本地事务。

CREATE TABLE inventory (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    sku_id BIGINT NOT NULL UNIQUE COMMENT '一 SKU 一行库存',
    stock INT NOT NULL DEFAULT 0 COMMENT '总库存',
    locked_stock INT NOT NULL DEFAULT 0 COMMENT '锁定库存（下单未支付占用，可售 = stock - locked_stock）',
    KEY idx_sku (sku_id)
) COMMENT '库存（订单域单一事实源，只接受条件更新，禁止先查后改）';

-- 初始化：从 product_sku 迁移存量数据
INSERT INTO inventory (sku_id, stock, locked_stock)
SELECT id, stock, locked_stock FROM product_sku;

-- 单一事实源纪律：product_sku 中的库存字段物理删除（保留即是第二个事实源，迟早有人往它写）
ALTER TABLE product_sku DROP COLUMN stock, DROP COLUMN locked_stock;
-- sales（销量，展示口径）保留在 product_sku：由订单域在锁定/释放时同步增减（进程内契约），
-- 拆分后升级为"销量事件驱动商家侧更新"（AP，最终一致）。
