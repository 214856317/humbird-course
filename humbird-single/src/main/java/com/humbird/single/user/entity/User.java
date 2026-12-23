package com.humbird.single.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户实体，对应 V1 建表脚本 humbird_user 表。
 */
@Data
@TableName("humbird_user")
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    /** BCrypt 加密后密码（60 字符），永不出库、永不回显 */
    private String password;

    private String nickname;
    private String phone;

    /** 1 正常 0 禁用 */
    private Integer status;

    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
