package com.humbird.single.order.service;

import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 业务单号生成器（初版）：前缀 + 秒级时间 + 3 位随机。
 * HF=订单（蜂鸟），PF=支付流水——同一个生成器，前缀区分单号家族；
 * 时间段用于客服报单一眼定位日期，随机段用于秒内去重。
 * 为什么不用数据库自增主键当单号：暴露单量（相邻单号间隔可估单）、
 * 分库分表必撞、单号要可读可报——主键不用来对外。
 * 初版遗留（有意保留，课上明说）：同秒高并发仍可能撞随机数、无机器位
 * 多实例不可用——初版的意义是先摘掉对自增的依赖，升级留给后续课。
 */
@Component
public class OrderNoGenerator {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyMMddHHmmss");

    public String next() {
        return next("HF");
    }

    public String next(String prefix) {
        return prefix + LocalDateTime.now().format(TS)
                + ThreadLocalRandom.current().nextInt(100, 1000);
    }
}
