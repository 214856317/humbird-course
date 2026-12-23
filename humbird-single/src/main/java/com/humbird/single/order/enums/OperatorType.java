package com.humbird.single.order.enums;

/**
 * 订单流转操作者类型（order_state_log.operator_type 取值）。
 * 与 OrderStatus 同一条纪律：状态码只在枚举定义，业务代码禁止裸写数字——
 * 留痕时 operatorType 一律 OperatorType.XXX.getCode()，谁在推动订单一眼可查。
 */
public enum OperatorType {

    USER(1, "用户"),
    MERCHANT(2, "商家"),
    SYSTEM(3, "系统"),
    RIDER(4, "骑手");

    private final int code;
    private final String text;

    OperatorType(int code, String text) {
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
