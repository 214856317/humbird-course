package com.humbird.single.controller;

import com.humbird.common.result.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 健康检查 + 规范示范接口：00-02 讲演示"统一返回体长什么样"。
 * 正式业务 Controller 从 01-02（用户模块）开始，按 controller/service/mapper/entity 包结构组织。
 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

    @GetMapping
    public R<Map<String, Object>> health() {
        return R.ok(Map.of(
                "app", "humbird-single",
                "time", LocalDateTime.now().toString()
        ));
    }
}
