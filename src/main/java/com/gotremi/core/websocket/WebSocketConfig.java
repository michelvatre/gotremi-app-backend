package com.gotremi.core.websocket;

import com.gotremi.core.config.CorsProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.util.List;

@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final TenantChannelInterceptor tenantChannelInterceptor;
    private final CorsProperties corsProperties;

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // Prefijos para tópicos broadcast (/topic) y colas privadas de usuario (/queue)
        config.enableSimpleBroker("/topic", "/queue");
        
        // Prefijo para mensajes entrantes desde clientes hacia @MessageMapping
        config.setApplicationDestinationPrefixes("/app");
        
        // Prefijo para destinos privados de usuario (/user/{userId}/queue/...)
        config.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        List<String> origins = corsProperties.getAllowedOrigins();
        String[] allowedOrigins = (origins != null && !origins.isEmpty())
                ? origins.toArray(new String[0])
                : new String[]{"*"};

        // Endpoint WebSocket estándar (para clientes nativos / Flutter / Postman)
        registry.addEndpoint("/ws-notifications")
                .setAllowedOriginPatterns(allowedOrigins);

        // Endpoint con fallback SockJS (para navegadores web / Angular)
        registry.addEndpoint("/ws-notifications")
                .setAllowedOriginPatterns(allowedOrigins)
                .withSockJS();
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(tenantChannelInterceptor);
    }
}
