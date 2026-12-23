package com.humbird.single.pay.dto;

import lombok.Data;

/** 网关回调请求体：网关按协议发什么我们收什么，验签之前一个字段都不能信。 */
@Data
public class PayNotifyRequest {

    private String payNo;

    private String orderNo;

    /** 回调金额（分）：与订单 pay_amount 逐分比对 */
    private Long amount;

    /** 1 支付成功 */
    private Integer status;

    private String sign;
}
