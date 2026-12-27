package com.whenwego.wwg.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import com.whenwego.wwg.feature.availability.ws.AvailabilityWebSocketHandler;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final AvailabilityWebSocketHandler availabilityWebSocketHandler;

    public WebSocketConfig(AvailabilityWebSocketHandler availabilityWebSocketHandler) {
        this.availabilityWebSocketHandler = availabilityWebSocketHandler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(availabilityWebSocketHandler, "/ws/availability")
                .setAllowedOriginPatterns("*");
    }
}
