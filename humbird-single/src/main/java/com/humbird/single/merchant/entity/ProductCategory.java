package com.humbird.single.merchant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 商品分类表，对应 V1__core_tables.sql 的 product_category（全字段）。 */
@Data
@TableName("product_category")
public class ProductCategory {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long merchantId;

    private String name;

    private Integer sort;

    /** 1 显示 0 隐藏 */
    private Integer status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
