package com.humbird.common.auth;

public class UserContext {

    private static final ThreadLocal<Long> USER_ID = new ThreadLocal<>();
    private static final ThreadLocal<String> ROLES = new ThreadLocal<>();

    public static void set(Long userId, String roles) {
        USER_ID.set(userId);
        ROLES.set(roles == null ? "" : roles);
    }

    public static Long get() {
        return USER_ID.get();
    }

    /** 当前用户是否拥有任一所需角色（roles 头形如 "rider,admin"） */
    public static boolean hasAnyRole(String... required) {
        String owned = ROLES.get() == null ? "" : ROLES.get();
        for (String r : required) {
            if (java.util.Arrays.asList(owned.split(",")).contains(r)) {
                return true;
            }
        }
        return false;
    }

    public static void clear() {
        USER_ID.remove();
        ROLES.remove();
    }

    private UserContext() {
    }

}
