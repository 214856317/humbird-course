package com.humbird.single.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 库存表（ADR-06：库存归属订单域）。
 * 为什么这张表在订单域而不是商家域：locked_stock 的生命周期与订单状态机绑死——
 * 下单锁定、支付占用、取消/关单/退款释放，四个写操作全部发生在订单事务里。
 * 表跟着"写入方"走：库存落订单库，扣减/释放就是本地事务，强一致不跨网络。
 */
@Data
@TableName("inventory")
public class Inventory {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 一 SKU 一行库存（唯一键） */
    private Long skuId;

    /** 总库存 */
    private Integer stock;

    /** 锁定库存（下单未支付占用，可售 = stock - locked_stock） */
    private Integer lockedStock;
}
