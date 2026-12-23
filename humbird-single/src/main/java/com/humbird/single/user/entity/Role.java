package com.humbird.single.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 角色实体，对应 V2__rbac_tables.sql 的 humbird_role 表（全字段）。 */
@Data
@TableName("humbird_role")
public class Role {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** user / merchant / rider / admin */
    private String roleCode;

    private String roleName;

    /** 1 正常 0 停用 */
    private Integer status;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
