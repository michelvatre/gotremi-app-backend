package com.gotremi.core.websocket;

import com.gotremi.core.notification.exception.NotificationErrorCode;
import com.gotremi.core.notification.exception.NotificationException;
import com.gotremi.core.security.JwtAuthoritiesConverter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class TenantChannelInterceptor implements ChannelInterceptor {

    private final JwtDecoder jwtDecoder;
    private final JwtAuthoritiesConverter jwtAuthoritiesConverter;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            accessor = StompHeaderAccessor.wrap(message);
        }

        StompCommand command = accessor.getCommand();
        if (command != null) {
            log.info("[WebSocket STOMP Inbound] Comando: {} | Destino: {} | Sesión: {} | Usuario: {}",
                    command,
                    accessor.getDestination() != null ? accessor.getDestination() : "N/A",
                    accessor.getSessionId(),
                    accessor.getUser() != null ? accessor.getUser().getName() : "ANONYMOUS");
        }

        if (StompCommand.CONNECT.equals(command)) {
            return handleConnect(message, accessor);
        } else if (StompCommand.SUBSCRIBE.equals(command)) {
            handleSubscribe(accessor);
        }

        return message;
    }

    private Message<?> handleConnect(Message<?> message, StompHeaderAccessor accessor) {
        log.debug("[WebSocket] Paso 1/3 - Procesando intento de conexión STOMP CONNECT.");

        String authHeader = accessor.getFirstNativeHeader("Authorization");
        if (authHeader == null || authHeader.isBlank()) {
            authHeader = accessor.getFirstNativeHeader("token");
        }

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            log.warn("[WebSocket] Conexión rechazada: Header Authorization Bearer no proporcionado.");
            throw new NotificationException(NotificationErrorCode.ERR_WEBSOCKET_UNAUTHORIZED);
        }

        String rawToken = authHeader.substring(7).trim();
        try {
            Jwt jwt = jwtDecoder.decode(rawToken);
            AbstractAuthenticationToken authToken = jwtAuthoritiesConverter.convert(jwt);

            String userId = jwt.getClaimAsString("sub");
            String clientId = jwt.getClaimAsString("client_id");
            String username = jwt.getClaimAsString("username");

            // Si client_id no viniera en el claim, fallback al header x-client-id
            if (clientId == null || clientId.isBlank()) {
                clientId = accessor.getFirstNativeHeader("x-client-id");
            }

            if (clientId == null || clientId.isBlank()) {
                clientId = "DEFAULT_TENANT";
            }

            StompPrincipal stompPrincipal = new StompPrincipal(
                    userId != null ? userId : "anonymous",
                    clientId,
                    username != null ? username : userId,
                    authToken != null ? authToken.getAuthorities() : List.of()
            );

            if (accessor.isMutable()) {
                accessor.setUser(stompPrincipal);
                return message;
            } else {
                StompHeaderAccessor mutableAccessor = StompHeaderAccessor.create(StompCommand.CONNECT);
                mutableAccessor.copyHeaders(accessor.getMessageHeaders());
                mutableAccessor.setUser(stompPrincipal);
                mutableAccessor.setLeaveMutable(true);
                return org.springframework.messaging.support.MessageBuilder.createMessage(message.getPayload(), mutableAccessor.getMessageHeaders());
            }

        } catch (JwtException ex) {
            log.warn("[WebSocket] Conexión rechazada: Fallo al validar token JWT. Causa: {}", ex.getMessage());
            throw new NotificationException(NotificationErrorCode.ERR_WEBSOCKET_UNAUTHORIZED, "Token JWT inválido o expirado.");
        }
    }

    private void handleSubscribe(StompHeaderAccessor accessor) {
        String destination = accessor.getDestination();
        StompPrincipal principal = (StompPrincipal) accessor.getUser();

        log.debug("[WebSocket] Paso 1/2 - Validando suscripción STOMP a destino: {}", destination);

        if (destination == null) {
            return;
        }

        // Validación de Tópicos de Tenant: /topic/tenants.{tenantId}.broadcast o /topic/tenants.{tenantId}.admin
        if (destination.startsWith("/topic/tenants.")) {
            String[] parts = destination.split("\\.");
            if (parts.length >= 2) {
                String requestedTenant = parts[1];
                if (principal == null || !requestedTenant.equals(principal.getTenantId())) {
                    log.warn("[WebSocket Security] Intento de suscripción cross-tenant bloqueado. UsuarioTenant={}, DestinoSolicitado={}",
                            principal != null ? principal.getTenantId() : "ANONYMOUS", destination);
                    throw new AccessDeniedException("No tiene autorización para suscribirse a notificaciones de este tenant.");
                }

                // Si el tópico es administrativo (.admin), validar permisos ADMIN del usuario
                if (parts.length >= 3 && "admin".equalsIgnoreCase(parts[2])) {
                    boolean esAdmin = principal.getAuthorities() != null && principal.getAuthorities().stream()
                            .anyMatch(a -> {
                                String auth = a.getAuthority().toUpperCase();
                                return auth.contains("ADMIN") || auth.startsWith("ROLE_ADMIN") || auth.contains("CONDOMINIO:ADMIN");
                            });
                    if (!esAdmin) {
                        log.warn("[WebSocket Security] Intento de suscripción no autorizado a canal administrativo. Usuario={}, Tenant={}",
                                principal.getName(), principal.getTenantId());
                        throw new AccessDeniedException("No tiene permisos administrativos para suscribirse a este canal.");
                    }
                    log.info("[WebSocket Security] Suscripción a canal administrativo autorizada para usuario: {}", principal.getName());
                }
            }
        }

        log.debug("[WebSocket] Paso 2/2 - Suscripción autorizada a: {}", destination);
    }
}
