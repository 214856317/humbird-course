-- =====================================================================
-- V2__rbac_tables.sql — 1B-02《四端权限入口》RBAC 两张表
-- 幂等：CREATE TABLE IF NOT EXISTS / INSERT IGNORE，可重复执行
-- =====================================================================

-- 1. 角色表：四种角色一套权限模型（user 用户 / merchant 商家 / rider 骑手 / admin 平台运营）
CREATE TABLE IF NOT EXISTS humbird_role (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '角色ID',
    role_code     VARCHAR(32)  NOT NULL COMMENT '角色编码：user/merchant/rider/admin',
    role_name     VARCHAR(64)  NOT NULL COMMENT '角色名称',
    status        TINYINT      NOT NULL DEFAULT 1 COMMENT '1 正常 0 停用',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (role_code)
) ENGINE = InnoDB COMMENT '角色表';

-- 2. 用户-角色关系表：多对多——一个人可以既是用户又是商家
CREATE TABLE IF NOT EXISTS humbird_user_role (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '关系ID',
    user_id       BIGINT       NOT NULL COMMENT '用户ID',
    role_id       BIGINT       NOT NULL COMMENT '角色ID',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_role (user_id, role_id),
    KEY idx_role_id (role_id)
) ENGINE = InnoDB COMMENT '用户角色关系表';

-- 3. 角色基础数据（id 固定，便于关系表授角色）
INSERT IGNORE INTO humbird_role (id, role_code, role_name, status) VALUES
    (1, 'user',     '普通用户', 1),
    (2, 'merchant', '商家',     1),
    (3, 'rider',    '骑手',     1),
    (4, 'admin',    '平台运营', 1);
