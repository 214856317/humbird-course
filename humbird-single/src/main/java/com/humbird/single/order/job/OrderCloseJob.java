package com.humbird.single.order.job;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.humbird.single.order.entity.Orders;
import com.humbird.single.order.enums.OrderStatus;
import com.humbird.single.order.mapper.OrderMapper;
import com.humbird.single.order.service.OrderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
public class OrderCloseJob {

    private final OrderMapper orderMapper;
    private final OrderService orderService;

    @Value("${order.close-timeout-minutes}")
    private int timeoutMinutes;

    @Value("${order.close-scan-batch}")
    private int batchSize;

    public OrderCloseJob(OrderMapper orderMapper, OrderService orderService) {
        this.orderMapper = orderMapper;
        this.orderService = orderService;
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    public void scan() {

        LocalDateTime deadline = LocalDateTime.now().minusMinutes(timeoutMinutes);

        List<Orders> stale = orderMapper.selectList(Wrappers.<Orders>lambdaQuery()
                .eq(Orders::getStatus, OrderStatus.WAIT_PAY.getCode())
                .lt(Orders::getCreateTime, deadline)
                .last("LIMIT " + batchSize));

        if(stale.isEmpty()) {
            return;
        }

        for(Orders orders : stale) {
//            System.out.println("订单取消兜底！！");
            try{
                if(orderService.close(orders.getId())) {
                    log.info("[关单兜底] 漏单已关：orderId={} orderNo={}", orders.getId(), orders.getOrderNo());
                }
            }catch (Exception e) {
                log.error("[关单兜底] 单笔关单失败（不挡批，下轮再扫）：orderId={}", orders.getId(), e);
            }

        }
    }

}
