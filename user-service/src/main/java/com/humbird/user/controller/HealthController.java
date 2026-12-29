package com.humbird.user.controller;

import com.humbird.common.result.R;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 空壳探活接口：验证"服务注册 + 网关路由 + 负载均衡"三个环节。
 * 2A-03 起真正的用户业务（/api/auth/**、/api/user/**）搬进来。
 */
@RestController
@RequestMapping("/api/user")
public class HealthController {

    @Value("${server.port}")
    private int port;

    @GetMapping("/health")
    public R<String> health() {
        return R.ok("user-service alive on port " + port);
    }
}
