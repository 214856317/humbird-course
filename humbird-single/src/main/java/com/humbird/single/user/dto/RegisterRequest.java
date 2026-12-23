package com.humbird.single.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 注册请求。格式校验靠注解在"门口"完成（1A-04 规范），业务校验（用户名占用）在 Service。
 */
@Data
public class RegisterRequest {

    @NotBlank(message = "username 不能为空")
    @Size(min = 4, max = 32, message = "username 长度需在 4~32 之间")
    private String username;

    @NotBlank(message = "password 不能为空")
    @Size(min = 6, max = 32, message = "password 长度需在 6~32 之间")
    private String password;

    @Size(max = 32, message = "nickname 过长")
    private String nickname;
}
