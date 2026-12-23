package com.humbird.single.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 订单主表（与 sql/1A-03/V1__core_tables.sql 的 orders 全字段对应） */
@Data
@TableName("orders")
public class Orders {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;

    private Long userId;

    private Long merchantId;

    /** 收货地址快照 */
    private String addressSnapshot;

    /** 订单总额（分） */
    private Long totalAmount;

    /** 实付金额（分） */
    private Long payAmount;

    /** 0 待支付 1 已支付 2 商家接单 3 配送中 4 已完成 5 已取消 6 退款中 7 已退款 */
    private Integer status;

    private LocalDateTime payTime;

    private LocalDateTime finishTime;

    private String remark;

    /** 乐观锁版本号（01-05 防超卖） */
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
