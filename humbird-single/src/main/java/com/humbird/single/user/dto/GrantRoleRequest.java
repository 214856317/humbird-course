package com.humbird.single.user.dto;

import lombok.Data;

/** 平台运营授予角色请求体。 */
@Data
public class GrantRoleRequest {

    /** 角色编码：user / merchant / rider / admin */
    private String roleCode;
}
