package com.humbird.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@EnableDiscoveryClient
// 只收编网关自己的包 + common 的验签器；
// 不能扫整个 com.humbird——common 里还有 servlet 体系的过滤器（InternalTokenFilter/TraceIdFilter），
// 网关是 WebFlux，classpath 没有 jakarta.servlet.*，扫到它们启动直接报 FileNotFoundException
@SpringBootApplication(scanBasePackages = {"com.humbird.gateway", "com.humbird.common.security"})
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
