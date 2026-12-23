package com.humbird.single.ws;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.Map;

@Slf4j
@Component
public class OrderPushService {

    private final ObjectMapper objectMapper;

    public OrderPushService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void pushAfterCommit(Long merchantUserId, Map<String, Object> payload) {
        if(!TransactionSynchronizationManager.isSynchronizationActive()) {
            doPush(merchantUserId, payload);
            return;
        }

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
              doPush(merchantUserId, payload);
            }
        });
    }

    private void doPush(Long merchantUserId, Map<String, Object> payload) {
        WebSocketSession webSocketSession = MerchantOrderPushHandler.SESSIONS.get(merchantUserId);
        // 条件方向别写反：null 或已关闭 = 不在线跳过（页面刷新拉接口兜底）；
        // 写成 != null 会变成"在线永远跳过、不在线直接 NPE"
        if (webSocketSession == null || !webSocketSession.isOpen()) {
            log.info("【商家推送】 商家不在线，跳过：userId = {}, event={} data ={} ", merchantUserId, payload.get("event") , payload);
            return;
        }
        try {
            webSocketSession.sendMessage(new TextMessage(objectMapper.writeValueAsString(payload)));
            log.info("【商家推送】 已推送: userId = {}, event={} data ={} ", merchantUserId, payload.get("event") , payload);
        } catch (Exception e) {
            log.error("【商家推送】 推送失败（不阻断业务，商家刷新页面可拉到最新） : userId = {}, event={}", merchantUserId, payload.get("event"), e);
        }
    }

}
