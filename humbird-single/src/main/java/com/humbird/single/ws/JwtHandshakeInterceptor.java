package com.humbird.single.ws;

import com.humbird.single.auth.JwtUtil;
import io.jsonwebtoken.Claims;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

/**
 * WebSocket 握手鉴权（缺 @Component 就不是 Spring bean，WebSocketConfig 注入不到——启动即失败）。
 * 时机：浏览器发起 WebSocket 连接的那一刻执行（每次建连跑一次，之后消息收发不再经过它）；
 * 职责：在"门"里验身份——验过才许升级协议，验不过连接根本建立不起来。
 * 浏览器 WS 带不了 Authorization 头，token 走 URL 参数 ?token=xxx。
 */
@Component
public class JwtHandshakeInterceptor implements HandshakeInterceptor {


    public static final String ATTR_USER_ID = "userId";
    private final JwtUtil jwtUtil;


    public JwtHandshakeInterceptor(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler wsHandler, Map<String, Object> attributes) throws Exception {

        if(!(request instanceof ServletServerHttpRequest servlet)) {
            return  false;
        }

        String token = servlet.getServletRequest().getParameter("token");

        Claims claims = token == null || token.isBlank() ? null : jwtUtil.parse(token);
        // 只认 accessToken（与登录拦截器同口径）：拿 refreshToken 连推送，一样拒之门外
        if (claims == null || !JwtUtil.TYPE_ACCESS.equals(claims.get(JwtUtil.CLAIM_TYPE))) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
        attributes.put(ATTR_USER_ID, Long.valueOf(claims.getSubject()));
        return true;

    }


    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler wsHandler, Exception exception) {

    }
}
