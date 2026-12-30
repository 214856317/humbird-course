package com.humbird.fulfillment.remote;

public enum OrderStatusMirror {
    DELIVERING(3, "配送中"),     // 抢单第二道卡 CAS 的目标态
    COMPLETED(4, "已完成"),      // 骑手送达
    READY(8, "已出餐");          // 可抢单 / 大厅可见

    private final int code;
    private final String text;

    OrderStatusMirror(int code, String text) {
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
