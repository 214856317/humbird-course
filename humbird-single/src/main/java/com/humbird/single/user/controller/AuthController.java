package com.humbird.single.user.controller;

import com.humbird.common.result.R;
import com.humbird.single.user.dto.LoginRequest;
import com.humbird.single.user.dto.RefreshTokenRequest;
import com.humbird.single.user.dto.RegisterRequest;
import com.humbird.single.user.dto.TokenResponse;
import com.humbird.single.user.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口：注册 / 登录 / 刷新 Token。三个接口都在拦截器放行清单里。
 */
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public R<Void> register(@Valid @RequestBody RegisterRequest req) {
        authService.register(req);
        return R.ok();
    }

    @PostMapping("/login")
    public R<TokenResponse> login(@Valid @RequestBody LoginRequest req) {
        return R.ok(authService.login(req));
    }

    @PostMapping("/refresh")
    public R<TokenResponse> refresh(@Valid @RequestBody RefreshTokenRequest req) {
        return R.ok(authService.refresh(req.getRefreshToken()));
    }
}
