package com.humbird.fulfillment.rider.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 配送/发货单，对应 V1__core_tables.sql 的 delivery_order（V3 补 rider_id）。 */
@Data
@TableName("delivery_order")
public class DeliveryOrder {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    /** 接单骑手（humbird_user.id，V3 新增） */
    private Long riderId;

    private String riderName;

    private String riderPhone;

    /** 0 待接单 1 已接单 2 已取餐 3 配送中 4 已送达 5 已取消 */
    private Integer status;

    private String pickupAddress;

    private String receiveAddress;

    private LocalDateTime dispatchTime;

    private LocalDateTime finishTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
