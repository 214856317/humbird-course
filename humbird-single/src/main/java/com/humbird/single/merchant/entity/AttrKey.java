package com.humbird.single.merchant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 商品属性名表（份量/辣度/杯型……），对应 V1__core_tables.sql 的 attr_key。 */
@Data
@TableName("attr_key")
public class AttrKey {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属 SPU（菜品） */
    private Long spuId;

    /** 属性名：如 份量、辣度 */
    private String attrName;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
