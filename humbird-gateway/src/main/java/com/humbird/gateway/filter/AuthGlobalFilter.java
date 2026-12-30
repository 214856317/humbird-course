package com.humbird.gateway.filter;

import com.humbird.common.security.JwtVerifier;
import io.jsonwebtoken.Claims;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class AuthGlobalFilter implements GlobalFilter, Ordered {


    private static final java.util.List<String> WHITE_LIST = java.util.List.of(
            "/api/auth/login", "/api/auth/register", "/api/health");

    private final JwtVerifier jwtVerifier;

    public AuthGlobalFilter(JwtVerifier jwtVerifier) {
        this.jwtVerifier = jwtVerifier;
    }


    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        if (!path.startsWith("/api/")) {
            // 大门只设防业务接口：页面 / 静态资源 / WebSocket 握手（自带 token 参数）直接放行
            return chain.filter(exchange);
        }
        if (WHITE_LIST.stream().anyMatch(path::startsWith)) {
            return chain.filter(exchange);   // 拿 token 的接口本身不放验
        }

        String auth = exchange.getRequest().getHeaders().getFirst("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        Claims claims = jwtVerifier.parse(auth.substring(7));
        if (claims == null || !"access".equals(claims.get("type"))) {
            // 拿 refreshToken 当 accessToken 用，也在这里被拦下
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }


        var mutated = exchange.getRequest().mutate()
                .header("X-User-Id", claims.getSubject())
                .header("X-User-Roles", String.valueOf(claims.getOrDefault("roles", "")))
                .build();

        return chain.filter(exchange.mutate().request(mutated).build());
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
