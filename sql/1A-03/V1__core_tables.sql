-- =====================================================================
-- V1__core_tables.sql —— 第 1 季核心表（演进式：第 2/3 季有独立迁移脚本）
-- 设计原则：订单保存商品快照（ADR-01），金额一律 BIGINT 存分（不用浮点）
-- 共 15 张表：用户域 2 + 商家域 7（含规格属性三表） + 订单域 2 + 支付 1 + 履约 1 + 售后 1 + 库域独立计数
-- =====================================================================

-- 1. 用户表
CREATE TABLE IF NOT EXISTS humbird_user (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID',
    username      VARCHAR(32)  NOT NULL COMMENT '登录名',
    password      VARCHAR(64)  NOT NULL COMMENT 'BCrypt 加密密码',
    nickname      VARCHAR(32)  NOT NULL DEFAULT '' COMMENT '昵称',
    phone         VARCHAR(16)  NOT NULL DEFAULT '' COMMENT '手机号',
    status        TINYINT      NOT NULL DEFAULT 1 COMMENT '1 正常 0 禁用',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username)
) ENGINE = InnoDB COMMENT '用户表';

-- 2. 收货地址表
CREATE TABLE IF NOT EXISTS humbird_address (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    user_id       BIGINT       NOT NULL COMMENT '所属用户',
    receiver      VARCHAR(32)  NOT NULL COMMENT '收件人',
    phone         VARCHAR(16)  NOT NULL COMMENT '联系电话',
    province      VARCHAR(32)  NOT NULL DEFAULT '',
    city          VARCHAR(32)  NOT NULL DEFAULT '',
    detail        VARCHAR(255) NOT NULL COMMENT '详细地址',
    is_default    TINYINT      NOT NULL DEFAULT 0 COMMENT '1 默认地址',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_user (user_id)
) ENGINE = InnoDB COMMENT '收货地址表';

-- 3. 商家/门店表（第 1 季商家与门店合一，降低建模门槛）
CREATE TABLE IF NOT EXISTS humbird_merchant (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    merchant_no   VARCHAR(32)  NOT NULL COMMENT '商家编号',
    store_name    VARCHAR(64)  NOT NULL COMMENT '门店名称',
    password      VARCHAR(64)  NOT NULL COMMENT '商家账号密码',
    logo          VARCHAR(255) NOT NULL DEFAULT '',
    address       VARCHAR(255) NOT NULL DEFAULT '',
    lng           DECIMAL(10,6) NOT NULL DEFAULT 0 COMMENT '经度（03-10 GEO 用）',
    lat           DECIMAL(10,6) NOT NULL DEFAULT 0 COMMENT '纬度',
    status        TINYINT      NOT NULL DEFAULT 0 COMMENT '0 待审核 1 营业中 2 休息 3 已停业',
    audit_status  TINYINT      NOT NULL DEFAULT 0 COMMENT '0 待审核 1 通过 2 驳回',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_merchant_no (merchant_no)
) ENGINE = InnoDB COMMENT '商家门店表';

-- 4. 商品分类表
CREATE TABLE IF NOT EXISTS product_category (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    merchant_id   BIGINT      NOT NULL COMMENT '所属商家',
    name          VARCHAR(32) NOT NULL COMMENT '分类名',
    sort          INT         NOT NULL DEFAULT 0 COMMENT '排序值',
    status        TINYINT     NOT NULL DEFAULT 1 COMMENT '1 显示 0 隐藏',
    create_time   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_merchant (merchant_id)
) ENGINE = InnoDB COMMENT '商品分类表';

-- 5a. 商品 SPU 表（菜品：黄焖鸡米饭——展示与信息的载体，本身无价格无库存）
CREATE TABLE IF NOT EXISTS product_spu (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    merchant_id   BIGINT        NOT NULL,
    category_id   BIGINT        NOT NULL,
    name          VARCHAR(128)  NOT NULL COMMENT '菜品名（SPU）',
    description   VARCHAR(512)  NOT NULL DEFAULT '' COMMENT '菜品描述',
    image         VARCHAR(255)  NOT NULL DEFAULT '' COMMENT '菜品主图',
    status        TINYINT       NOT NULL DEFAULT 1 COMMENT '1 上架 0 下架',
    create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_merchant (merchant_id),
    KEY idx_category (category_id)
) ENGINE = InnoDB COMMENT '商品 SPU 表（菜品）';

-- 5b. 商品 SKU 表（可下单规格：微辣/大份——价格库存的最小销售单元，秒杀扣减主战场）
CREATE TABLE IF NOT EXISTS product_sku (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    merchant_id   BIGINT        NOT NULL,
    spu_id        BIGINT        NOT NULL COMMENT '所属 SPU（菜品）',
    name          VARCHAR(128)  NOT NULL COMMENT '规格名（如：微辣大份）',
    price         BIGINT        NOT NULL COMMENT '售价（分）',
    stock         INT           NOT NULL DEFAULT 0 COMMENT '总库存（防超卖主战场）',
    locked_stock  INT           NOT NULL DEFAULT 0 COMMENT '锁定库存（下单未支付占用，可售 = stock - locked_stock）',
    sales         INT           NOT NULL DEFAULT 0 COMMENT '月销量',
    status        TINYINT       NOT NULL DEFAULT 1 COMMENT '1 上架 0 下架 2 售罄',
    create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_merchant (merchant_id),
    KEY idx_spu (spu_id)
) ENGINE = InnoDB COMMENT '商品 SKU 表（规格）';

-- 6. 订单主表
CREATE TABLE IF NOT EXISTS orders (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    order_no      VARCHAR(32)   NOT NULL COMMENT '业务订单号（02-08 改造为雪花 ID）',
    user_id       BIGINT        NOT NULL,
    merchant_id   BIGINT        NOT NULL,
    address_snapshot VARCHAR(512) NOT NULL COMMENT '收货地址快照',
    total_amount  BIGINT        NOT NULL COMMENT '订单总额（分）',
    pay_amount    BIGINT        NOT NULL COMMENT '实付金额（分）',
    status        TINYINT       NOT NULL DEFAULT 0 COMMENT '0 待支付 1 已支付 2 商家接单 3 配送中 4 已完成 5 已取消 6 退款中 7 已退款',
    pay_time      DATETIME      NULL,
    finish_time   DATETIME      NULL,
    remark        VARCHAR(255)  NOT NULL DEFAULT '',
    version       INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本号（01-05 防超卖）',
    create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_user (user_id, create_time),
    KEY idx_merchant (merchant_id, status)
) ENGINE = InnoDB COMMENT '订单主表';

-- 7. 订单明细表（商品快照：商品信息下单时冻结）
CREATE TABLE IF NOT EXISTS order_item (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    order_id      BIGINT        NOT NULL,
    sku_id        BIGINT        NOT NULL,
    spu_name      VARCHAR(128)  NOT NULL COMMENT '菜品名快照（SPU）',
    sku_name      VARCHAR(128)  NOT NULL COMMENT '规格名快照（SKU，如：微辣大份）',
    sku_image     VARCHAR(255)  NOT NULL DEFAULT '',
    price         BIGINT        NOT NULL COMMENT '成交单价快照（分）',
    quantity      INT           NOT NULL COMMENT '数量',
    create_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_order (order_id)
) ENGINE = InnoDB COMMENT '订单明细表';

-- 8. 订单状态流转表（01-06 状态机驱动的数据基础）
CREATE TABLE IF NOT EXISTS order_state_log (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    order_id      BIGINT       NOT NULL,
    from_status   TINYINT      NOT NULL,
    to_status     TINYINT      NOT NULL,
    operator_type TINYINT      NOT NULL COMMENT '1 用户 2 商家 3 系统 4 骑手',
    operator_id   BIGINT       NOT NULL DEFAULT 0,
    remark        VARCHAR(128) DEFAULT NULL COMMENT '备注（如：用户超时未支付，系统自动取消）',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_order (order_id)
) ENGINE = InnoDB COMMENT '订单状态流转记录';

-- 9. 支付流水表
CREATE TABLE IF NOT EXISTS payment_record (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    pay_no        VARCHAR(32)  NOT NULL COMMENT '支付流水号',
    order_no      VARCHAR(32)  NOT NULL,
    amount        BIGINT       NOT NULL COMMENT '支付金额（分）',
    channel       TINYINT      NOT NULL DEFAULT 1 COMMENT '1 模拟网关',
    status        TINYINT      NOT NULL DEFAULT 0 COMMENT '0 处理中 1 成功 2 失败',
    callback_time DATETIME     NULL,
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_pay_no (pay_no),
    KEY idx_order (order_no)
) ENGINE = InnoDB COMMENT '支付流水表';

-- =====================================================================
-- 10. 规格属性三表（SPU 的「份量 / 辣度」模型：三表组合出具体 SKU）
-- =====================================================================

-- 10a. 属性名表（如：份量、辣度）
CREATE TABLE IF NOT EXISTS attr_key (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    spu_id        BIGINT       NOT NULL COMMENT '所属 SPU（菜品）',
    attr_name     VARCHAR(32)  NOT NULL COMMENT '属性名：如 份量、辣度',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_spu (spu_id)
) ENGINE = InnoDB COMMENT '商品属性名表';

-- 10b. 属性值表（如：大份、小份、微辣、中辣）
CREATE TABLE IF NOT EXISTS attr_value (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    attr_key_id   BIGINT       NOT NULL COMMENT '所属属性名',
    attr_value    VARCHAR(32)  NOT NULL COMMENT '属性值：如 大份、小份、微辣、中辣',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_key (attr_key_id)
) ENGINE = InnoDB COMMENT '商品属性值表';

-- 10c. SKU-属性关联表（核心：把大份(ID:1)和微辣(ID:3)组合在一起，指向具体的 SKU(ID:1001)）
CREATE TABLE IF NOT EXISTS sku_attr_relation (
    sku_id         BIGINT      NOT NULL COMMENT 'SKU ID',
    attr_key_id    BIGINT      NOT NULL COMMENT '属性名 ID：关联份量、辣度等',
    attr_value_id  BIGINT      NOT NULL COMMENT '属性值 ID：关联大份、微辣等',
    create_time    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (sku_id, attr_key_id, attr_value_id)
) ENGINE = InnoDB COMMENT 'SKU-属性关联表';

-- =====================================================================
-- 11. 配送/发货表（履约域 v1.0 最小实现）
-- =====================================================================
CREATE TABLE IF NOT EXISTS delivery_order (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    order_id        BIGINT       NOT NULL COMMENT '关联订单',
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
    KEY idx_order (order_id)
) ENGINE = InnoDB COMMENT '配送发货单';

-- =====================================================================
-- 12. 售后/退款表（退款单生命周期：申请→审核→退款）
-- =====================================================================
CREATE TABLE IF NOT EXISTS after_sale (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    after_sale_no  VARCHAR(32)  NOT NULL COMMENT '售后单号',
    order_id       BIGINT       NOT NULL COMMENT '关联订单',
    type           TINYINT      NOT NULL DEFAULT 1 COMMENT '1 仅退款 2 退货退款',
    refund_amount  BIGINT       NOT NULL COMMENT '退款金额（分）',
    reason         VARCHAR(255) NOT NULL DEFAULT '' COMMENT '申请原因',
    status         TINYINT      NOT NULL DEFAULT 0 COMMENT '0 待审核 1 审核通过 2 已退款 3 已驳回 4 已取消',
    audit_time     DATETIME     NULL COMMENT '审核时间',
    audit_remark   VARCHAR(255) NOT NULL DEFAULT '' COMMENT '审核备注',
    create_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_after_sale_no (after_sale_no),
    KEY idx_order (order_id)
) ENGINE = InnoDB COMMENT '售后退款单';
