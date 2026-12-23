package com.humbird.single;

import com.humbird.common.trace.TraceIdFilter;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 「蜂鸟生活」单体启动类。
 * 第 1 季所有业务功能都写在这个模块里；
 * 第 2 季按 user/merchant/product/order/stock/promotion 六个包拆出微服务后，本模块退役。
 */
@EnableScheduling   // 激活 @Scheduled 兜底轮询（订单超时自动关单的兜底扫描）
@SpringBootApplication(scanBasePackages = "com.humbird")
public class HumBirdApplication {

    public static void main(String[] args) {
        SpringApplication.run(HumBirdApplication.class, args);
    }

    @Configuration
    static class WebConfig {
        @Bean
        public FilterRegistrationBean<TraceIdFilter> traceIdFilter() {
            FilterRegistrationBean<TraceIdFilter> bean = new FilterRegistrationBean<>(new TraceIdFilter());
            bean.addUrlPatterns("/*");
            return bean;
        }
    }
}
