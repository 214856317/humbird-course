package com.humbird.single.merchant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 商家门店表，对应 V1__core_tables.sql 的 humbird_merchant（第 1 季商家与门店合一）。 */
@Data
@TableName("humbird_merchant")
public class Merchant {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String merchantNo;

    /** 绑定的商家账号（humbird_user.id），登录后按它隔离门店数据 */
    private Long userId;

    private String storeName;

    private String password;

    private String logo;

    private String address;

    private BigDecimal lng;

    private BigDecimal lat;

    /** 0 待审核 1 营业中 2 休息 3 已停业 */
    private Integer status;

    /** 0 待审核 1 通过 2 驳回 */
    private Integer auditStatus;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
