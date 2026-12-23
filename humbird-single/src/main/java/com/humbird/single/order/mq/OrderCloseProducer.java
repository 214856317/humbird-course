package com.humbird.single.order.mq;

import apache.rocketmq.v2.MessageOrBuilder;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Slf4j
@Component
public class OrderCloseProducer {

    /**
     * 关单延迟消息TOPIC： 消费者按同一个topic消费
     */
    public static final String TOPIC = "order-close-delay";


    private final RocketMQTemplate rocketMQTemplate;

    @Value("${order.close-delay-level}")
    private int delayLevel;

    public OrderCloseProducer(RocketMQTemplate rocketMQTemplate) {
        this.rocketMQTemplate = rocketMQTemplate;
    }


    public void sendAfterCommit(OrderCloseMessage closeMessage) {
        if(!TransactionSynchronizationManager.isSynchronizationActive()) {
            doSend(closeMessage);
            return;
        }

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
               doSend(closeMessage);
            }
        });
    }

    private void doSend(OrderCloseMessage msg) {

        try{
            rocketMQTemplate.syncSend(TOPIC, MessageBuilder.withPayload(msg).build(), 3000 , delayLevel);
            log.info("[关单消息] 延迟消息已发送 level={}：orderId={} orderNo={}",
                    delayLevel, msg.getOrderId(), msg.getOrderNo());
        }catch (Exception e) {
            log.error("[关单消息] 延迟消息发送失败（不阻断下单，漏单交兜底轮询）：orderId={} orderNo={}",
                    msg.getOrderId(), msg.getOrderNo(), e);
        }

    }
}
