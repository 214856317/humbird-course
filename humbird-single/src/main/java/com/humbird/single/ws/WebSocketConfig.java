package com.humbird.single.ws;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {


    private final MerchantOrderPushHandler merchantOrderPushHandler;
    private final JwtHandshakeInterceptor jwtHandshakeInterceptor;

    public WebSocketConfig(MerchantOrderPushHandler merchantOrderPushHandler, JwtHandshakeInterceptor jwtHandshakeInterceptor) {
        this.merchantOrderPushHandler = merchantOrderPushHandler;
        this.jwtHandshakeInterceptor = jwtHandshakeInterceptor;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
         registry.addHandler(merchantOrderPushHandler, "/ws/merchant")
                 .addInterceptors(jwtHandshakeInterceptor)
                 .setAllowedOrigins("*");
    }
}
