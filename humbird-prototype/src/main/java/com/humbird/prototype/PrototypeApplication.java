package com.humbird.prototype;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 蜂鸟生活四端原型启动类。
 * <p>定位：给学生的「体感」工具——四端可完整点通业务闭环（下单→支付→接单→出餐→抢单→送达），
 * 但不接数据库与缓存，内存数据重启即清空。B 阶段正式功能在 humbird-single 中带写实现。</p>
 * <p>scanBasePackages 带上 com.humbird：复用 humbird-common 的全局异常处理器，
 * 业务异常统一由 @RestControllerAdvice 转成 R.fail 返回给前端 toast。</p>
 */
@SpringBootApplication(scanBasePackages = "com.humbird")
public class PrototypeApplication {

    public static void main(String[] args) {
        SpringApplication.run(PrototypeApplication.class, args);
    }
}
