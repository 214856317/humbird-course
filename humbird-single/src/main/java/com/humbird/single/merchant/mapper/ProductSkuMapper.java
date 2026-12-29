package com.humbird.single.merchant.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.humbird.single.merchant.entity.ProductSku;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ProductSkuMapper extends BaseMapper<ProductSku> {

    /**
     * 条件更新预扣库存（乐观锁）：判定与扣减同一条原子 SQL，无"先查后改"窗口期。
     * 影响行数 = 0 即库存不足 / 已下架，调用方抛 4004。
     */
    @Update("UPDATE product_sku SET locked_stock = locked_stock + #{qty}, sales = sales + #{qty} "
            + "WHERE id = #{skuId} AND status = 1 AND stock - locked_stock >= #{qty}")
    int lockStock(@Param("skuId") Long skuId, @Param("qty") Integer qty);

    /**
     * 释放预扣库存（取消订单退座）：锁定与销量一起回退——销量口径 = 有效下单量
     * （下单加、取消减，"取消 = 这单没发生过"，对账自洽）。GREATEST 防负数兜底。
     */
    @Update("UPDATE product_sku SET locked_stock = GREATEST(locked_stock - #{qty}, 0), "
            + "sales = GREATEST(sales - #{qty}, 0) WHERE id = #{skuId}")
    int releaseStock(@Param("skuId") Long skuId, @Param("qty") Integer qty);
}