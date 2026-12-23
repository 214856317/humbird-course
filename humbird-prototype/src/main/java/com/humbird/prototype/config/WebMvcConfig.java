package com.humbird.prototype.config;

import com.humbird.common.result.ErrorCode;
import com.humbird.common.result.R;
import com.humbird.prototype.auth.TokenStore;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.charset.StandardCharsets;

/**
 * 原型登录拦截器：只拦 /api/proto/**，请求头 X-Auth-Token 校验，未登录返回 401。
 * <p>不用 Spring Security，B 阶段在 humbird-single 里换成真实鉴权链路（网关/Token 拦截器 + 权限体系）。</p>
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final TokenStore tokenStore;
    private final ObjectMapper objectMapper;

    public WebMvcConfig(TokenStore tokenStore, ObjectMapper objectMapper) {
        this.tokenStore = tokenStore;
        this.objectMapper = objectMapper;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new AuthInterceptor())
                .addPathPatterns("/api/proto/**");
    }

    class AuthInterceptor implements HandlerInterceptor {
        @Override
        public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
                throws Exception {
            String token = request.getHeader("X-Auth-Token");
            if (tokenStore.isValid(token)) {
                return true;
            }
            response.setStatus(401);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write(
                    objectMapper.writeValueAsString(R.fail(ErrorCode.UNAUTHORIZED)));
            return false;
        }
    }
}
