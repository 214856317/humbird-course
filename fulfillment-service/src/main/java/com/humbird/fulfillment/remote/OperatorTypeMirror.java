package com.humbird.fulfillment.remote;

public enum OperatorTypeMirror {

    USER(1, "用户"),
    MERCHANT(2, "商家"),
    SYSTEM(3, "系统"),
    RIDER(4, "骑手");

    private final int code;
    private final String text;

    OperatorTypeMirror(int code, String text) {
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
