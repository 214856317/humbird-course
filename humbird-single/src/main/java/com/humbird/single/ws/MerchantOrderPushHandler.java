package com.humbird.single.ws;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 商家端推送 Handler：登记簿模式——连接建立按 userId 登记进 ConcurrentHashMap，
 * 推送时按 userId 拿 session 直接发。单体所有连接同属一个进程，推送是进程内方法调用；
 * 拆分后骑手/商家连接与订单事件不在同一实例，登记簿失效——分布式推送留后续课（伏笔）。
 */
@Slf4j
@Component
public class MerchantOrderPushHandler extends TextWebSocketHandler {

    /** 在线登记簿：userId → 会话。同一账号重复连接（刷新页面）以最新会话为准 */
    public static final ConcurrentHashMap<Long, WebSocketSession> SESSIONS = new ConcurrentHashMap<>();


    /**
     * 连接建立回调：握手成功、长连接正式可用的那一刻执行——**登记簿登记**。
     * 从握手 attributes 里取回 userId（JwtHandshakeInterceptor 发的身份牌），
     * 按 userId 登记 session——之后 OrderPushService 推送就是拿这张"花名册"按 userId 找人。
     * 重复连接（商家刷新页面）触发 put 覆盖：旧连接若还活着就主动关掉——
     * 同一账号只保留最新一条，避免往死会话里写推送。
     */
    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        Long userId = (Long) session.getAttributes().get(JwtHandshakeInterceptor.ATTR_USER_ID);
        WebSocketSession old = SESSIONS.put(userId, session);
        if (old != null && old.isOpen()) {
            old.close();   // 旧连接挤掉：同一账号只保留最新一条
        }
        log.info("[商家推送] 长连接建立：userId={}（当前在线 {}）", userId, SESSIONS.size());
    }


    /**
     * 连接关闭回调：商家关页面/刷新/网络断开时执行——**登记簿摘人**。
     * 关键细节：先比对"登记簿里这条 userId 记的是不是我"再摘——
     * 商家刷新页面时新连接已顶掉旧连接，旧连接的关闭事件随后才到；
     * 不比对就摘，会把新连接误摘掉（商家莫名其妙收不到推送）。
     */
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        Long userId = (Long) session.getAttributes().get(JwtHandshakeInterceptor.ATTR_USER_ID);
        if (userId != null && SESSIONS.get(userId) == session) {
            SESSIONS.remove(userId);   // 只摘自己的：防止挤掉旧连接后，旧连接的关闭事件误摘新连接
        }
        log.info("[商家推送] 长连接关闭：userId={}（当前在线 {}）", userId, SESSIONS.size());
    }
}
