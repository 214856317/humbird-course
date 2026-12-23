package com.humbird.common.result;

import lombok.Getter;

/**
 * 全局错误码。
 * 分段约定：0 成功；1xxx 通用；2xxx 用户域；3xxx 商家/商品域；4xxx 订单域；5xxx 支付域。
 * 课程中每个域新增错误码都从这里扩展，错误码表同步维护在 docs/adr 同级的 error-codes.md。
 */
@Getter
public enum ErrorCode {

    SUCCESS(0, "success"),

    SYSTEM_ERROR(1000, "系统繁忙，请稍后重试"),
    PARAM_INVALID(1001, "参数校验失败"),
    UNAUTHORIZED(1002, "未登录或登录已过期"),
    FORBIDDEN(1003, "无权限访问"),

    USER_NOT_FOUND(2001, "用户不存在"),
    PASSWORD_ERROR(2002, "账号或密码错误"),
    TOKEN_EXPIRED(2003, "登录已过期，请重新登录"),
    ADDRESS_NOT_FOUND(2004, "收货地址不存在"),

    MERCHANT_NOT_FOUND(3001, "商家不存在"),
    SKU_OFF_SHELF(3002, "商品已下架或售罄"),

    ORDER_NOT_FOUND(4001, "订单不存在"),
    ORDER_STATE_ILLEGAL(4002, "订单状态不允许该操作"),
    ORDER_DUPLICATE(4003, "请勿重复提交订单"),
    STOCK_NOT_ENOUGH(4004, "库存不足"),

    PAY_CALLBACK_DUPLICATE(5001, "支付回调重复，已忽略"),
    PAY_AMOUNT_MISMATCH(5002, "支付金额校验失败");



    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
