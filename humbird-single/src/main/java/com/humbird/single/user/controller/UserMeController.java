package com.humbird.single.user.controller;

import com.humbird.common.result.R;
import com.humbird.single.auth.RequireRole;
import com.humbird.single.auth.UserContext;
import com.humbird.single.user.service.UserProfileService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 当前登录用户信息：课堂验证拦截器与 UserContext 用（后续讲次逐步扩展为正式用户接口）。
 * 分层纪律：控制器只做转发，查询在 UserProfileService——控制器里看不到任何一个 mapper。
 *
 * identity：前端四端入口的路由依据——只要登录即可调（不限角色），返回用户名与角色编码集合。
 * me()：保留 1B-01 教学口径（@RequireRole("user")），admin 调它 1003 是预期反向教学点。
 */
@RestController
@RequestMapping("/api/user")
public class UserMeController {

    private final UserProfileService userProfileService;

    public UserMeController(UserProfileService userProfileService) {
        this.userProfileService = userProfileService;
    }

    @GetMapping("/me")
    @RequireRole("user")
    public R<Map<String, Object>> me() {
        return R.ok(Map.of("userId", UserContext.get()));
    }

    /** 登录用户的身份与角色集合：前端据此决定能进哪个端的界面（后端 @RequireRole 仍是最终防线）。 */
    @GetMapping("/identity")
    public R<Map<String, Object>> identity() {
        return R.ok(userProfileService.identity(UserContext.get()));
    }
}
