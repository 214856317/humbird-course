package com.humbird.single.merchant.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** 新建分类（商品管理前置步骤）。 */
@Data
public class CreateCategoryRequest {
    @NotBlank(message = "分类名不能为空")
    private String name;
    /** 排序号，可选；不传则排在本店已有分类之后 */
    private Integer sort;
}
