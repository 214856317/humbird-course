package com.humbird.single.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.humbird.single.order.entity.Inventory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 库存 Mapper（订单域）。
 * 纪律（ADR-06）：inventory 只接受条件更新 SQL，任何调用方不得"先查后改"——
 * 判定与扣减必须在同一条原子 SQL 里完成，影响行数就是胜负判定。
 */
@Mapper
public interface InventoryMapper extends BaseMapper<Inventory> {

    /**
     * 条件更新预扣库存（乐观锁）：判定与扣减同一条原子 SQL，无"先查后改"窗口期。
     * 影响行数 = 0 即库存不足，调用方抛 4004。
     * （原 ProductSkuMapper.lockStock 平移：只换表名，条件更新写法原样保留。）
     */
    @Update("UPDATE inventory SET locked_stock = locked_stock + #{qty} "
            + "WHERE sku_id = #{skuId} AND stock - locked_stock >= #{qty}")
    int lockStock(@Param("skuId") Long skuId, @Param("qty") Integer qty);

    /**
     * 释放预扣库存（取消/关单/退款退座）。GREATEST 防负数兜底。
     * 注意：销量不在本表——sales 留在 product_sku（商家域），由 ProductStatsApi 契约同步，
     * 拆分后升级为销量事件（order-service 发、merchant-service 消费）。
     */
    @Update("UPDATE inventory SET locked_stock = GREATEST(locked_stock - #{qty}, 0) "
            + "WHERE sku_id = #{skuId}")
    int releaseStock(@Param("skuId") Long skuId, @Param("qty") Integer qty);
}
