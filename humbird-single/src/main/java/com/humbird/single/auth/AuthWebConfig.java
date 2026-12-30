package com.humbird.single.auth;

import com.humbird.single.user.entity.Role;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 注册登录拦截器；excludePath 是放行清单——只有"没有凭证也能调"的接口允许出现。
 */
@Configuration
public class AuthWebConfig implements WebMvcConfigurer {

    private final LoginInterceptor loginInterceptor;

    private final RoleInterceptor roleInterceptor;

    public AuthWebConfig(LoginInterceptor loginInterceptor, RoleInterceptor roleInterceptor) {
        this.loginInterceptor = loginInterceptor;
        this.roleInterceptor = roleInterceptor;
    }

    /**
     * 无需凭证的接口放行清单。
     * 支付回调与模拟收银台在列：网关不是用户，没有 JWT——它的身份靠验签证明，放行只是放它进门，进门后还有验签把关。
     * /internal/** 也在列：服务间调用的钥匙是 X-Internal-Token（InternalTokenFilter 把守），
     * 不是用户 JWT——登录拦截器放行 ≠ 裸奔，两套鉴权各管各的门。
     */
    private static final String[] OPEN_APIS = {
            "/auth/register", "/auth/login", "/auth/refresh", "/api/health",
            "/api/pay/notify", "/api/pay/gateway/**",
            "/internal/**",
            "/ws/**"
    };

    /** 静态资源（登录页 + 四端工作台）：不需要凭证，两个拦截器都放行 */
    private static final String[] STATIC_PATHS = {
            "/", "/index.html", "/app.html", "/css/**", "/js/**", "/favicon.ico"
    };

    /** 两道门共用一份放行清单 = 接口放行 + 静态资源放行 */
    private static final String[] EXCLUDE_PATHS;

    static {
        EXCLUDE_PATHS = new String[OPEN_APIS.length + STATIC_PATHS.length];
        System.arraycopy(OPEN_APIS, 0, EXCLUDE_PATHS, 0, OPEN_APIS.length);
        System.arraycopy(STATIC_PATHS, 0, EXCLUDE_PATHS, OPEN_APIS.length, STATIC_PATHS.length);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(loginInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(EXCLUDE_PATHS);

        registry.addInterceptor(roleInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(EXCLUDE_PATHS);
    }
}
