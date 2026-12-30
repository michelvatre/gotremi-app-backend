package com.gotremi.core.websocket;

import com.gotremi.core.notification.exception.NotificationErrorCode;
import com.gotremi.core.notification.exception.NotificationException;
import com.gotremi.core.security.AdminAuthorityEvaluator;
import com.gotremi.core.security.JwtAuthoritiesConverter;
import com.gotremi.core.security.JwtBlacklistService;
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
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Component
@RequiredArgsConstructor
public class TenantChannelInterceptor implements ChannelInterceptor {

    private static final int MAX_SUBSCRIPTIONS_PER_SESSION = 6;
    private static final Set<String> ALLOWED_USER_DESTINATIONS = Set.of(
            "/user/queue/notifications",
            "/user/queue/badge-count"
    );

    private final JwtDecoder jwtDecoder;
    private final JwtAuthoritiesConverter jwtAuthoritiesConverter;
    private final JwtBlacklistService jwtBlacklistService;
    private final ConcurrentHashMap<String, AtomicInteger> sessionSubscriptions = new ConcurrentHashMap<>();

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            accessor = StompHeaderAccessor.wrap(message);
        }

        StompCommand command = accessor.getCommand();
        if (command != null) {
            log.debug("[WebSocket STOMP Inbound] Comando: {} | Destino: {} | Sesión: {} | Usuario: {}",
                    command,
                    accessor.getDestination() != null ? accessor.getDestination() : "N/A",
                    accessor.getSessionId(),
                    accessor.getUser() != null ? accessor.getUser().getName() : "ANONYMOUS");
        }

        if (StompCommand.CONNECT.equals(command)) {
            return handleConnect(message, accessor);
        } else if (StompCommand.SUBSCRIBE.equals(command)) {
            handleSubscribe(accessor);
        } else if (StompCommand.SEND.equals(command)) {
            handleSend(accessor);
        } else if (StompCommand.UNSUBSCRIBE.equals(command)) {
            handleUnsubscribe(accessor);
        } else if (StompCommand.DISCONNECT.equals(command)) {
            handleDisconnect(accessor);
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

            if (userId == null || userId.isBlank() || clientId == null || clientId.isBlank()) {
                log.warn("[WebSocket Security] Conexión rechazada: JWT sin claims obligatorios sub o client_id.");
                throw new NotificationException(
                        NotificationErrorCode.ERR_WEBSOCKET_UNAUTHORIZED,
                        "Token JWT incompleto: se requieren los claims sub y client_id.");
            }

            String jti = jwt.getId();
            String tokenHash = (jti == null || jti.isBlank()) && jwtBlacklistService != null
                    ? jwtBlacklistService.sha256Hex(rawToken)
                    : null;

            StompPrincipal stompPrincipal = new StompPrincipal(
                    userId.trim(),
                    clientId.trim(),
                    username != null && !username.isBlank() ? username.trim() : userId.trim(),
                    authToken != null ? authToken.getAuthorities() : List.of(),
                    jwt.getExpiresAt(),
                    jti,
                    tokenHash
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

    private void handleSend(StompHeaderAccessor accessor) {
        String user = accessor.getUser() != null ? accessor.getUser().getName() : "ANONYMOUS";
        log.warn("[WebSocket Security] Envío STOMP SEND bloqueado (canal solo lectura). Usuario={}, Sesión={}, Destino={}",
                user, accessor.getSessionId(), accessor.getDestination());
        throw new AccessDeniedException("El canal WebSocket es de solo lectura; el envío directo de mensajes no está permitido.");
    }

    private void handleSubscribe(StompHeaderAccessor accessor) {
        if (!(accessor.getUser() instanceof StompPrincipal principal)) {
            log.warn("[WebSocket Security] Suscripción rechazada: sesión no autenticada. Destino={}", accessor.getDestination());
            throw new AccessDeniedException("Sesión WebSocket no autenticada.");
        }

        if (principal.isTokenExpired()) {
            log.warn("[WebSocket Security] Suscripción rechazada: JWT expirado. Usuario={}, Sesión={}",
                    principal.getName(), accessor.getSessionId());
            throw new AccessDeniedException("La sesión WebSocket ha expirado. Reconecte con un token vigente.");
        }

        if (jwtBlacklistService != null
                && jwtBlacklistService.isRevokedByJtiOrHash(principal.getJti(), principal.getTokenHash())) {
            log.warn("[WebSocket Security] Suscripción rechazada: JWT revocado en blacklist. Usuario={}, Sesión={}",
                    principal.getName(), accessor.getSessionId());
            throw new AccessDeniedException("La sesión WebSocket fue revocada. Reconecte con un token vigente.");
        }

        String destination = accessor.getDestination();
        if (destination == null || destination.isBlank()) {
            throw new AccessDeniedException("Destino de suscripción inválido.");
        }

        log.debug("[WebSocket] Paso 1/2 - Validando suscripción STOMP a destino: {}", destination);

        boolean allowedUserDestination = ALLOWED_USER_DESTINATIONS.contains(destination);
        String broadcastTopic = "/topic/tenants." + principal.getTenantId() + ".broadcast";
        String adminTopic = "/topic/tenants." + principal.getTenantId() + ".admin";

        if (allowedUserDestination || broadcastTopic.equals(destination)) {
            // Destino permitido en lista blanca
        } else if (adminTopic.equals(destination)) {
            boolean esAdmin = AdminAuthorityEvaluator.isAdmin(principal.getAuthorities());
            if (!esAdmin) {
                log.warn("[WebSocket Security] Intento de suscripción no autorizado a canal administrativo. Usuario={}, Tenant={}",
                        principal.getName(), principal.getTenantId());
                throw new AccessDeniedException("No tiene permisos administrativos para suscribirse a este canal.");
            }
            log.info("[WebSocket Security] Suscripción a canal administrativo autorizada para usuario: {}", principal.getName());
        } else if (destination.startsWith("/topic/tenants.")) {
            log.warn("[WebSocket Security] Intento de suscripción cross-tenant o subtópico inválido bloqueado. UsuarioTenant={}, DestinoSolicitado={}",
                    principal.getTenantId(), destination);
            throw new AccessDeniedException("No tiene autorización para suscribirse a notificaciones de este tenant.");
        } else {
            log.warn("[WebSocket Security] Suscripción bloqueada por deny-by-default. Usuario={}, Destino={}",
                    principal.getName(), destination);
            throw new AccessDeniedException("Destino de suscripción no permitido.");
        }

        String sessionId = accessor.getSessionId();
        if (sessionId != null && !sessionId.isBlank()) {
            AtomicInteger counter = sessionSubscriptions.computeIfAbsent(sessionId, k -> new AtomicInteger(0));
            if (counter.incrementAndGet() > MAX_SUBSCRIPTIONS_PER_SESSION) {
                counter.decrementAndGet();
                log.warn("[WebSocket Security] Límite de suscripciones excedido. Usuario={}, Sesión={}, Máx={}",
                        principal.getName(), sessionId, MAX_SUBSCRIPTIONS_PER_SESSION);
                throw new AccessDeniedException("Se excedió el límite máximo de suscripciones permitidas por sesión.");
            }
        }

        log.debug("[WebSocket] Paso 2/2 - Suscripción autorizada a: {}", destination);
    }

    private void handleUnsubscribe(StompHeaderAccessor accessor) {
        String sessionId = accessor.getSessionId();
        if (sessionId != null) {
            sessionSubscriptions.computeIfPresent(sessionId, (k, counter) -> {
                if (counter.get() > 0) {
                    counter.decrementAndGet();
                }
                return counter;
            });
        }
    }

    private void handleDisconnect(StompHeaderAccessor accessor) {
        String sessionId = accessor.getSessionId();
        if (sessionId != null) {
            sessionSubscriptions.remove(sessionId);
        }
    }
}
