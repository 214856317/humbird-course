package com.humbird.single.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 订单状态流转记录，对应 V1__core_tables.sql 的 order_state_log（状态机数据基础）。 */
@Data
@TableName("order_state_log")
public class OrderStateLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    private Integer fromStatus;

    private Integer toStatus;

    /** 1 用户 2 商家 3 系统 4 骑手 */
    private Integer operatorType;

    private Long operatorId;

    private String remark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
