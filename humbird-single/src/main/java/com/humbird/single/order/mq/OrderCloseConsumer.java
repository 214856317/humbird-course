package com.humbird.single.order.mq;


import com.humbird.single.order.service.OrderService;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RocketMQMessageListener(topic = OrderCloseProducer.TOPIC, consumerGroup = "humbird-order-close-consumer")
public class OrderCloseConsumer implements RocketMQListener<OrderCloseMessage> {

    private final OrderService orderService;

    public OrderCloseConsumer(OrderService orderService) {
        this.orderService = orderService;
    }


    @Override
    public void onMessage(OrderCloseMessage message) {
        boolean closed = orderService.close(message.getOrderId());
        if(closed) {
            log.info("[关单消费者] 延迟消息到期关单成功：orderId={} orderNo={}",
                    message.getOrderId(), message.getOrderNo());
        }else {
            log.info("[关单消费者] 消息到期但订单已非待支付（支付回调先到），放弃关单：orderNo={}",
                    message.getOrderNo());
        }
    }
}
