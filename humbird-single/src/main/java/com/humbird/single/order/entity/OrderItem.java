package com.humbird.single.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 订单明细表（与 V1__core_tables.sql 的 order_item 全字段对应——快照字段的落点，ADR-01） */
@Data
@TableName("order_item")
public class OrderItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    private Long skuId;

    /** 菜品名快照（SPU） */
    private String spuName;

    /** 规格名快照（SKU，如：微辣大份） */
    private String skuName;

    private String skuImage;

    /** 成交单价快照（分） */
    private Long price;

    private Integer quantity;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
