-- 1B-08 抢单池改造：delivery_order.order_id 唯一键——一单一条池记录，乐观锁才有唯一靶子
-- 执行前先查历史重复（有则先人工清理，课程环境通常为空）：
SELECT order_id, COUNT(*) c FROM delivery_order GROUP BY order_id HAVING c > 1;
ALTER TABLE delivery_order ADD UNIQUE KEY uk_order (order_id);
