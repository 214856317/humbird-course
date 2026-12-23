package com.humbird.single.merchant.enums;

/**
 * 门店状态（humbird_merchant.status / audit_status 取值）。
 * 与 OrderStatus 同一条纪律：状态码只在枚举定义，业务代码禁止裸写数字。
 * 两个字段共用一套码值但语义不同：
 * status   —— 营业状态：0 待审核（未开张）/ 1 营业中；
 * audit_status —— 审核状态：0 待审核 / 1 通过 / 2 驳回。
 * 审核通过 = audit_status 置 1 + status 置 1（未开张过的店）——两个动作同一事务口径。
 */
public enum MerchantStatus {

    PENDING(0, "待审核"),
    OPEN(1, "营业中/审核通过"),
    REJECTED(2, "驳回");

    private final int code;
    private final String text;

    MerchantStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }
}
