package com.humbird.single.auth;

/**
 * 当前登录用户上下文：拦截器在 preHandle 写入，afterCompletion 清理。
 * Controller/Service 直接 UserContext.get() 取当前用户，替代 1A-04 写死的 userId=1001L。
 */
public final class UserContext {

    private static final ThreadLocal<Long> USER_ID = new ThreadLocal<>();

    public static void set(Long userId) {
        USER_ID.set(userId);
    }

    public static Long get() {
        return USER_ID.get();
    }

    public static void clear() {
        USER_ID.remove();
    }

    private UserContext() {
    }
}
