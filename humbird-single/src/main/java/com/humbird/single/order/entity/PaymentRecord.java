package com.humbird.single.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 支付流水（对应核心库表脚本的 payment_record 全字段） */
@Data
@TableName("payment_record")
public class PaymentRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 支付流水号：网关侧的唯一凭证，uk_pay_no 兜底 */
    private String payNo;

    private String orderNo;

    /** 支付金额（分）：钱的账只认分，不用 double */
    private Long amount;

    /** 1 模拟网关（预留 2 微信 3 支付宝） */
    private Integer channel;

    /** 0 处理中 1 成功 2 失败 */
    private Integer status;

    /** 网关回调到达时间 */
    private LocalDateTime callbackTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
