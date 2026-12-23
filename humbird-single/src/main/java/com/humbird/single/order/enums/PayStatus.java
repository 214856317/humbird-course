package com.humbird.single.order.enums;

/**
 * 支付流水状态（payment_record.status 取值）。
 * 与 OrderStatus 同一条纪律：状态码只在枚举定义，业务代码禁止裸写数字。
 * 口径：流水是"钱的账"——0 处理中 / 1 支付成功 / 2 支付失败；
 * 0→1 的唯一入口是支付回调（验签 + 金额比对 + 幂等三防线之后），点按钮改不动它。
 */
public enum PayStatus {

    PROCESSING(0, "处理中"),
    SUCCESS(1, "支付成功"),
    FAILED(2, "支付失败");

    private final int code;
    private final String text;

    PayStatus(int code, String text) {
        this.code = code;
        this.text = text;
    }

    public int getCode() {
        return code;
    }

    public String getText() {
        return text;
    }

    /** 码值 → 文案：状态查询接口直接返回 payStatusText，前端不再各自翻译 */
    public static String textOf(int code) {
        for (PayStatus s : values()) {
            if (s.code == code) {
                return s.text;
            }
        }
        return "未知状态(" + code + ")";
    }
}
