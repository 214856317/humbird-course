package com.humbird.prototype.controller;

import com.humbird.common.result.R;
import com.humbird.prototype.auth.TokenStore;
import lombok.Data;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 假登录（原型专用）：仅超管 admin/admin123，内存 UUID token。
 */
@RestController
@RequestMapping("/api/auth")
public class StubAuthController {

    private final TokenStore tokenStore;

    public StubAuthController(TokenStore tokenStore) {
        this.tokenStore = tokenStore;
    }

    @Data
    public static class LoginBody {
        private String username;
        private String password;
    }

    @PostMapping("/login")
    public R<Map<String, Object>> login(@RequestBody LoginBody body) {
        if (!tokenStore.verify(body.getUsername(), body.getPassword())) {
            // 复用 common 的错误码语义：账号或密码错误
            return R.fail(2002, "账号或密码错误（原型仅支持 admin/admin123）");
        }
        String token = tokenStore.issue(body.getUsername());
        return R.ok(Map.of(
                "token", token,
                "displayName", TokenStore.ADMIN_DISPLAY_NAME
        ));
    }

    @GetMapping("/me")
    public R<Map<String, Object>> me(@RequestHeader(value = "X-Auth-Token", required = false) String token) {
        if (!tokenStore.isValid(token)) {
            return R.fail(1002, "未登录或登录已过期");
        }
        return R.ok(Map.of(
                "username", TokenStore.ADMIN_USERNAME,
                "displayName", TokenStore.ADMIN_DISPLAY_NAME
        ));
    }

    @PostMapping("/logout")
    public R<Void> logout(@RequestHeader(value = "X-Auth-Token", required = false) String token) {
        tokenStore.remove(token);
        return R.ok();
    }
}
