package com.humbird.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * 演示扩展点：全局过滤器（2A-02 第二小节走读用）。
 * GlobalFilter 对所有路由生效——和只作用于单条路由的 GatewayFilter 相区别。
 * 这里的形态就是 2A-03 的 AuthGlobalFilter 的骨架：前置逻辑 + chain.filter + 后置逻辑。
 */
@Component
public class LogGlobalFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(LogGlobalFilter.class);

    /** 前置处理在 chain.filter 之前；后置处理用 then 挂在响应返回之后 */
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        long start = System.currentTimeMillis();
        String path = exchange.getRequest().getPath().value();

        // ===== 前置：请求进门时 =====
        log.info("[网关] 进门 {} {}", exchange.getRequest().getMethod(), path);

        return chain.filter(exchange)
                // ===== 后置：响应出门时（对比单体 Filter 的 FilterChain.doFilter 之后的写法） =====
                .then(Mono.fromRunnable(() -> log.info(
                        "[网关] 出门 {} 耗时 {}ms 状态码 {}",
                        path,
                        System.currentTimeMillis() - start,
                        exchange.getResponse().getStatusCode())));
    }

    /** 数值越小越先执行。验签类过滤器必须比它更早（负值），2A-03 的 AuthGlobalFilter 用 -100 */
    @Override
    public int getOrder() {
        return 0;
    }
}
