package com.humbird.single.merchant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 商品 SKU 表（与 V1__core_tables.sql 的 product_sku 全字段对应） */
@Data
@TableName("product_sku")
public class ProductSku {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long merchantId;

    private Long spuId;

    // 羊肉串
    private String name;

    /** 售价（分） */
    private Long price;

    /** 月销量（展示口径；库存已按 ADR-06 拆到订单域 inventory 表，本表不再存 stock/locked_stock） */
    private Integer sales;

    /** 1 上架 0 下架 2 售罄 */
    private Integer status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

}
