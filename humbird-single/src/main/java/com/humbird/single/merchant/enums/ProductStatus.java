package com.humbird.single.merchant.enums;

/**
 * 商品状态（product_spu.status / product_sku.status / product_category.status 取值）。
 * 与 OrderStatus 同一条纪律：状态码只在枚举定义，业务代码禁止裸写数字。
 * 口径：SPU/分类只用 OFF_SHELF / ON_SHELF；SKU 额外有 SOLD_OUT（售罄仍上架，只是不可售）。
 */
public enum ProductStatus {

    OFF_SHELF(0, "下架"),
    ON_SHELF(1, "上架"),
    SOLD_OUT(2, "售罄");

    private final int code;
    private final String text;

    ProductStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    /** 码值 → 文案：管理视图需要展示商品状态时使用 */
    public static String textOf(int code) {
        for (ProductStatus s : values()) {
            if (s.code == code) {
                return s.text;
            }
        }
        return "未知状态(" + code + ")";
    }
}
