package com.humbird.single.merchant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 商品属性值表（大份/小份/微辣/中辣……），对应 V1__core_tables.sql 的 attr_value。 */
@Data
@TableName("attr_value")
public class AttrValue {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属属性名（attr_key.id） */
    private Long attrKeyId;

    /** 属性值：如 大份、小份、微辣、中辣 */
    private String attrValue;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
