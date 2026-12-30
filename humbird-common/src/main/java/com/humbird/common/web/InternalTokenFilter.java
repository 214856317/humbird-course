package com.humbird.common.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;


/**
 * 只在 Servlet 栈装配（单体/fulfillment）：WebFlux 的网关 classpath 没有 jakarta.servlet.*，
 * 不加条件会被组件扫描解析父类时 FileNotFoundException 打挂。
 */
@Component
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class InternalTokenFilter extends OncePerRequestFilter {

    @Value("${humbird.internal-token}")
    private String token;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) throws ServletException {
        return token== null|| token.isBlank() || !request.getRequestURI().startsWith("/internal");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        if(!token.equals(request.getHeader("X-Internal-Token"))) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":9403,\"message\":\"internal api forbidden\",\"data\":null}");
            return;
        }

        filterChain.doFilter(request,response);
    }
}
