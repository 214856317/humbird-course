-- ============================================================
-- 1A-04 课堂演示数据（幂等：重复执行不报错、不产生重复行）
-- 覆盖：用户 → 地址 → 商家 → 分类 → SPU → SKU → 属性三表（共 9 个域行）
-- 课堂动作：把本文件放到 humbird-course/sql/seed-1A-04.sql
-- 用法（MySQL 已在 docker 里跑起来后，宿主机执行）：
--   docker exec -i humbird-mysql mysql -uroot -proot123 humbird < sql/seed-1A-04.sql
-- 验证：
--   docker exec -it humbird-mysql mysql -uroot -proot123 humbird
--     -e "SELECT id,username,nickname,status FROM humbird_user;
--         SELECT id,receiver,phone FROM humbird_address;
--         SELECT id,merchant_no,store_name,status FROM humbird_merchant;
--         SELECT id,name FROM product_category;
--         SELECT id,name,status FROM product_spu;
--         SELECT id,name,price,stock,locked_stock,sales,status FROM product_sku;
--         SELECT id,attr_name FROM attr_key;
--         SELECT id,attr_value FROM attr_value;
--         SELECT * FROM sku_attr_relation;"
-- 预期：user id=1001 zhangsan；address id=5 张三（user_id=1001）；merchant id=1 科技园店；
--       category id=1 招牌主食；spu id=1 黄焖鸡米饭；sku id=1 微辣大份 1800 分 stock=100 status=1；
--       attr_key 1=份量 2=辣度；attr_value 1=大份 2=小份 3=微辣 4=中辣；
--       sku_attr_relation：(1,1,1)+(1,2,3) → sku1 = 大份+微辣
-- ============================================================

-- 1. 用户（订单固定用户 1001；password 为 BCrypt 格式占位，登录验证是 1B-01 的课，本课不校验）
INSERT IGNORE INTO humbird_user
    (id, username, password, nickname, phone, status, create_time, update_time)
VALUES
    (1001, 'zhangsan', '$2a$10$CoursePlaceholderHashValue0000000000000000000000000000', '张三', '13800000001', 1, NOW(), NOW());

-- 2. 收货地址（订单固定用户 1001 的地址，addressId=5 是冒烟请求里的入参）
INSERT IGNORE INTO humbird_address
    (id, user_id, receiver, phone, province, city, detail, is_default, create_time, update_time)
VALUES
    (5, 1001, '张三', '13800000001', '广东省', '深圳市', '南山区科技园 3-502', 1, NOW(), NOW());

-- 3. 商家门店（第 1 季商家与门店合一；status=1 营业中，audit_status=1 审核通过）
INSERT IGNORE INTO humbird_merchant
    (id, merchant_no, store_name, password, logo, address, lng, lat, status, audit_status, create_time, update_time)
VALUES
    (1, 'HM0001', '黄焖鸡米饭（科技园店）', '$2a$10$CoursePlaceholderHashValue0000000000000000000000000000', '', '深圳市南山区科技园 3-501', 113.943200, 22.540500, 1, 1, NOW(), NOW());

-- 4. 商品类目（product_spu.category_id 逻辑外键指向它，非本课查询目标，补全链条）
INSERT IGNORE INTO product_category
    (id, merchant_id, name, sort, status, create_time, update_time)
VALUES
    (1, 1, '招牌主食', 1, 1, NOW(), NOW());

-- 5. 菜品 SPU：黄焖鸡米饭（课堂口播主角；SPU 本身无价格无库存）
INSERT IGNORE INTO product_spu
    (id, merchant_id, category_id, name, description, image, status, create_time, update_time)
VALUES
    (1, 1, 1, '黄焖鸡米饭', '1A-04 课堂演示菜品', '', 1, NOW(), NOW());

-- 6. 规格 SKU：微辣大份，售价 1800 分 = 18.00 元（查库验证的预期值）
INSERT IGNORE INTO product_sku
    (id, merchant_id, spu_id, name, price, stock, locked_stock, sales, status, create_time, update_time)
VALUES
    (1, 1, 1, '微辣大份', 1800, 100, 0, 0, 1, NOW(), NOW());

-- 7/8/9. 规格属性三表：前端选「份量=大份 + 辣度=微辣」→ 组合命中 sku_id=1
-- 属性名（一份 SPU 两问：多大份？多辣？）
INSERT IGNORE INTO attr_key
    (id, spu_id, attr_name, create_time, update_time)
VALUES
    (1, 1, '份量', NOW(), NOW()),
    (2, 1, '辣度', NOW(), NOW());

-- 属性值（每问的候选答案）
INSERT IGNORE INTO attr_value
    (id, attr_key_id, attr_value, create_time, update_time)
VALUES
    (1, 1, '大份', NOW(), NOW()),
    (2, 1, '小份', NOW(), NOW()),
    (3, 2, '微辣', NOW(), NOW()),
    (4, 2, '中辣', NOW(), NOW());

-- SKU-属性关联（组合唯一确定 SKU：大份+微辣 → sku 1；以后加"中辣大份"就是新 sku + 新关联行）
INSERT IGNORE INTO sku_attr_relation
    (sku_id, attr_key_id, attr_value_id, create_time, update_time)
VALUES
    (1, 1, 1, NOW(), NOW()),
    (1, 2, 3, NOW(), NOW());
