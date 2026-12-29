package com.humbird.single.merchant.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * SKU-属性关联表，对应 V1__core_tables.sql 的 sku_attr_relation。
 * 联合主键 (sku_id, attr_key_id, attr_value_id)——一条记录表示"该 SKU 拥有该属性名下的该属性值"，
 * 全表按 sku_id 汇总即得到 SKU 的规格组合读模型（如 {辣度:微辣, 份量:大份}）。
 * 只读不写，不标 @TableId（联合主键不走 MP 单主键机制）。
 */
@Data
@TableName("sku_attr_relation")
public class SkuAttrRelation {

    private Long skuId;

    private Long attrKeyId;

    private Long attrValueId;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
