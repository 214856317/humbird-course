package com.humbird.fulfillment.rider.enums;

/**
 * 配送单状态机（delivery_order.status 取值）。
 * 与 OrderStatus 同一条纪律：状态码只在枚举定义，业务代码禁止裸写数字。
 * 口径：delivery_order 状态是 orders 状态机的跟随者——orders 是 source of truth，
 * 两者不一致时以 orders 为准。
 */
public enum DeliveryStatus {

    PENDING_CLAIM(0, "待接单"),
    CLAIMED(1, "已接单"),
    PICKED_UP(2, "已取餐"),
    DELIVERING(3, "配送中"),
    FINISHED(4, "已送达"),
    CANCELLED(5, "已取消");

    /**
     * SQL 注解专用编译期常量：@Update 的 SQL 字符串拼接要求编译期常量，
     * 枚举 .getCode() 不是常量表达式，所以另立字面量 int 常量供 Mapper 注解拼接
     * （与枚举码值一一对应，改动枚举时必须同步——枚举本尊是唯一权威定义）。
     */
    public static final int PENDING_CLAIM_CODE = 0;   // 待接单
    public static final int CLAIMED_CODE = 1;         // 已接单

    private final int code;
    private final String text;

    DeliveryStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    /** 码值 → 文案：列表接口需要展示配送状态时使用 */
    public static String textOf(int code) {
        for (DeliveryStatus s : values()) {
            if (s.code == code) {
                return s.text;
            }
        }
        return "未知状态(" + code + ")";
    }
}
