package com.gotremi.core.websocket;

import com.gotremi.core.config.CorsProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;

import java.util.List;

@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private static final int MAX_MESSAGE_SIZE_BYTES = 16 * 1024;
    private static final int SEND_BUFFER_SIZE_LIMIT_BYTES = 512 * 1024;
    private static final int SEND_TIME_LIMIT_MS = 15 * 1000;
    private static final long HEARTBEAT_INTERVAL_MS = 10_000L;

    private final TenantChannelInterceptor tenantChannelInterceptor;
    private final CorsProperties corsProperties;

    @Bean
    public ThreadPoolTaskScheduler wsHeartbeatTaskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("ws-heartbeat-");
        scheduler.initialize();
        return scheduler;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // Prefijos para tópicos broadcast (/topic) y colas privadas de usuario (/queue)
        config.enableSimpleBroker("/topic", "/queue")
                .setHeartbeatValue(new long[]{HEARTBEAT_INTERVAL_MS, HEARTBEAT_INTERVAL_MS})
                .setTaskScheduler(wsHeartbeatTaskScheduler());
        
        // Prefijo para mensajes entrantes desde clientes hacia @MessageMapping
        config.setApplicationDestinationPrefixes("/app");
        
        // Prefijo para destinos privados de usuario (/user/{userId}/queue/...)
        config.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        List<String> origins = corsProperties.getAllowedOrigins();
        // Fail-closed: si no hay orígenes configurados, no permitir wildcard "*"
        String[] allowedOrigins = (origins != null && !origins.isEmpty())
                ? origins.toArray(new String[0])
                : new String[0];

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

    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registry) {
        registry.setMessageSizeLimit(MAX_MESSAGE_SIZE_BYTES);
        registry.setSendBufferSizeLimit(SEND_BUFFER_SIZE_LIMIT_BYTES);
        registry.setSendTimeLimit(SEND_TIME_LIMIT_MS);
    }
}
