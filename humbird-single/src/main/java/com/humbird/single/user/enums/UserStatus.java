package com.humbird.single.user.enums;

/**
 * 用户账号状态（humbird_user.status 取值）。
 * 与 OrderStatus 同一条纪律：状态码只在枚举定义，业务代码禁止裸写数字。
 * 口径：禁用后登录与刷新 Token 立即被拒（AuthService 有 status 校验）——
 * 禁用是运营动作，生效不靠重启不靠缓存过期。
 */
public enum UserStatus {

    DISABLED(0, "禁用"),
    ENABLED(1, "正常");

    private final int code;
    private final String text;

    UserStatus(int code, String text) {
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
