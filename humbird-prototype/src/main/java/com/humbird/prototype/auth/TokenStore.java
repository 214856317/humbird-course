package com.humbird.prototype.auth;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 内存 token 存储（原型专用）。
 * <p>简化点：不引入 Spring Security / JWT，超管 admin 登录成功即发一个 UUID token，
 * 存 ConcurrentHashMap；进程重启即失效。B 阶段替换为真实的登录态 + Redis 会话。</p>
 */
@Component
public class TokenStore {

    /** 仅有一个超级账号 */
    public static final String ADMIN_USERNAME = "admin";
    public static final String ADMIN_PASSWORD = "admin123";
    public static final String ADMIN_DISPLAY_NAME = "平台管理员";

    private final Map<String, String> tokenToUsername = new ConcurrentHashMap<>();

    public boolean verify(String username, String password) {
        return ADMIN_USERNAME.equals(username) && ADMIN_PASSWORD.equals(password);
    }

    public String issue(String username) {
        String token = UUID.randomUUID().toString().replace("-", "");
        tokenToUsername.put(token, username);
        return token;
    }

    public boolean isValid(String token) {
        return token != null && tokenToUsername.containsKey(token);
    }

    public void remove(String token) {
        if (token != null) {
            tokenToUsername.remove(token);
        }
    }
}
