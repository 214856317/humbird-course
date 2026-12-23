package com.humbird.single.merchant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Map;

/** 新建规格（SKU）。 */
@Data
public class CreateSkuRequest {
    @NotNull(message = "菜品不能为空")
    private Long spuId;
    @NotBlank(message = "规格名不能为空")
    private String name;
    @NotNull(message = "价格不能为空")
    private Long price;
    @NotNull(message = "库存不能为空")
    private Integer stock;
    /** 规格组合，可选，形如 {"辣度":"微辣","份量":"大份"}（原型同款；落 attr_key/attr_value/sku_attr_relation） */
    private Map<String, String> attrs;
}
