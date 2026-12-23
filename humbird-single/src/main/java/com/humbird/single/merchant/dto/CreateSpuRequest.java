package com.humbird.single.merchant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 新建菜品（SPU）。 */
@Data
public class CreateSpuRequest {
    @NotNull(message = "分类不能为空")
    private Long categoryId;
    @NotBlank(message = "菜品名不能为空")
    private String name;
    private String description;
    /** 商品图 URL（先调 /api/merchant/upload 拿到），可空 */
    private String image;
}
