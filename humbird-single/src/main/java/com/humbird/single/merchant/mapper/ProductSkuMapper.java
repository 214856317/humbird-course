package com.humbird.single.merchant.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.humbird.single.merchant.entity.ProductSku;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * SKU Mapper（商家域）。
 * ADR-06 之后本 Mapper 不再碰库存：stock/locked_stock 已拆到订单域 inventory 表
 * （见 InventoryMapper），product_sku 只剩展示口径的 sales——而 sales 的唯一写入方
 * 是商家域，所以增减入口收口在这里，由 ProductStatsApi 契约对外提供。
 */
@Mapper
public interface ProductSkuMapper extends BaseMapper<ProductSku> {

    /**
     * 加销量（订单域下单锁定时经 ProductStatsApi 调用，进程内同事务）。
     * 拆分后本 SQL 退居商家服务内部，由销量事件消费者触发。
     */
    @Update("UPDATE product_sku SET sales = sales + #{qty} WHERE id = #{skuId}")
    int increaseSales(@Param("skuId") Long skuId, @Param("qty") Integer qty);

    /**
     * 减销量（取消/关单/退款释放时调用）。GREATEST 防负数兜底。
     * 销量口径 = 有效下单量（下单加、取消减，"取消 = 这单没发生过"，对账自洽）。
     */
    @Update("UPDATE product_sku SET sales = GREATEST(sales - #{qty}, 0) WHERE id = #{skuId}")
    int decreaseSales(@Param("skuId") Long skuId, @Param("qty") Integer qty);
}
