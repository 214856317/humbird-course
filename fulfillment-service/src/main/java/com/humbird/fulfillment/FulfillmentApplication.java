package com.humbird.fulfillment;



import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@EnableDiscoveryClient
// 按需收编 common：web = InternalTokenFilter（/internal/** 服务间令牌），
// exception = GlobalExceptionHandler（R 信封统一返回）。
// 不能扫整个 com.humbird——JwtVerifier 强制要 humbird.jwt.secret，
// 而 fulfillment 只认网关写的请求头、不解析 JWT，装了它反而启动失败。
@SpringBootApplication(scanBasePackages = {"com.humbird.fulfillment",
        "com.humbird.common.web", "com.humbird.common.exception"})
public class FulfillmentApplication {

    public static void main(String[] args) {
        SpringApplication.run(FulfillmentApplication.class, args);
    }
}
