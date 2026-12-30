package com.gotremi.core.notification;

import com.gotremi.core.notification.exception.NotificationException;
import com.gotremi.core.security.JwtAuthoritiesConverter;
import com.gotremi.core.security.JwtBlacklistService;
import com.gotremi.core.websocket.StompPrincipal;
import com.gotremi.core.websocket.TenantChannelInterceptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TenantChannelInterceptorTest {

    @Mock
    private JwtDecoder jwtDecoder;

    @Mock
    private JwtAuthoritiesConverter jwtAuthoritiesConverter;

    @Mock
    private JwtBlacklistService jwtBlacklistService;

    @InjectMocks
    private TenantChannelInterceptor interceptor;

    private MessageChannel channel;

    @BeforeEach
    void setUp() {
        channel = mock(MessageChannel.class);
    }

    @Test
    @DisplayName("Debe autenticar sesión STOMP CONNECT y extraer StompPrincipal con client_id")
    void testConnectWithValidJwt() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.addNativeHeader("Authorization", "Bearer valid-token-123");
        Message<?> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        Jwt jwt = new Jwt(
                "valid-token-123",
                Instant.now(),
                Instant.now().plusSeconds(3600),
                Map.of("alg", "RS256"),
                Map.of(
                        "sub", "b9fcf72b-3b04-4c51-8ee5-fb8fd66d128b",
                        "client_id", "app_panaderia_123",
                        "username", "michelvatre"
                )
        );

        when(jwtDecoder.decode("valid-token-123")).thenReturn(jwt);
        when(jwtAuthoritiesConverter.convert(jwt)).thenReturn(new UsernamePasswordAuthenticationToken("user", "n/a", List.of()));

        Message<?> result = interceptor.preSend(message, channel);
        StompHeaderAccessor resultAccessor = StompHeaderAccessor.wrap(result);

        assertThat(resultAccessor.getUser()).isInstanceOf(StompPrincipal.class);
        StompPrincipal principal = (StompPrincipal) resultAccessor.getUser();
        assertThat(principal.getName()).isEqualTo("b9fcf72b-3b04-4c51-8ee5-fb8fd66d128b");
        assertThat(principal.getTenantId()).isEqualTo("app_panaderia_123");
        assertThat(principal.getUsername()).isEqualTo("michelvatre");
    }

    @Test
    @DisplayName("Debe rechazar STOMP CONNECT si falta el token de autorización")
    void testConnectWithoutTokenFails() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        Message<?> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThatThrownBy(() -> interceptor.preSend(message, channel))
                .isInstanceOf(NotificationException.class);
    }

    @Test
    @DisplayName("Debe permitir SUBSCRIBE al tópico propio del tenant")
    void testSubscribeLegitimateTenantTopic() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/topic/tenants.app_panaderia_123.broadcast");
        accessor.setUser(new StompPrincipal("user-1", "app_panaderia_123", "user1", Set.of()));
        Message<?> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        Message<?> result = interceptor.preSend(message, channel);
        assertThat(result).isNotNull();
    }

    @Test
    @DisplayName("Debe bloquear con AccessDeniedException el intento de SUBSCRIBE a un tenant ajeno")
    void testSubscribeCrossTenantTopicDenied() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/topic/tenants.app_condominio_999.broadcast");
        accessor.setUser(new StompPrincipal("user-1", "app_panaderia_123", "user1", Set.of()));
        Message<?> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThatThrownBy(() -> interceptor.preSend(message, channel))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("No tiene autorización para suscribirse a notificaciones de este tenant");
    }

    @Test
    @DisplayName("Debe rechazar STOMP CONNECT si el JWT no contiene client_id aunque el cliente envíe x-client-id")
    void testConnectWithoutClientIdClaimRejected() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.addNativeHeader("Authorization", "Bearer token-no-client");
        accessor.addNativeHeader("x-client-id", "tenant_spoofed");
        Message<?> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        Jwt jwt = new Jwt(
                "token-no-client",
                Instant.now(),
                Instant.now().plusSeconds(3600),
                Map.of("alg", "RS256"),
                Map.of("sub", "user-123")
        );

        when(jwtDecoder.decode("token-no-client")).thenReturn(jwt);
        when(jwtAuthoritiesConverter.convert(jwt)).thenReturn(new UsernamePasswordAuthenticationToken("user", "n/a", List.of()));

        assertThatThrownBy(() -> interceptor.preSend(message, channel))
                .isInstanceOf(NotificationException.class);
    }

    @Test
    @DisplayName("Debe rechazar STOMP CONNECT si el JWT no contiene sub")
    void testConnectWithoutSubClaimRejected() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.addNativeHeader("Authorization", "Bearer token-no-sub");
        Message<?> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        Jwt jwt = new Jwt(
                "token-no-sub",
                Instant.now(),
                Instant.now().plusSeconds(3600),
                Map.of("alg", "RS256"),
                Map.of("client_id", "app_panaderia_123")
        );

        when(jwtDecoder.decode("token-no-sub")).thenReturn(jwt);
        when(jwtAuthoritiesConverter.convert(jwt)).thenReturn(new UsernamePasswordAuthenticationToken("user", "n/a", List.of()));

        assertThatThrownBy(() -> interceptor.preSend(message, channel))
                .isInstanceOf(NotificationException.class);
    }

    @Test
    @DisplayName("Debe bloquear todo comando STOMP SEND porque el canal es solo lectura")
    void testSendCommandAlwaysDenied() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        accessor.setDestination("/topic/tenants.app_panaderia_123.broadcast");
        accessor.setUser(new StompPrincipal("user-1", "app_panaderia_123", "user1", Set.of()));
        Message<?> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThatThrownBy(() -> interceptor.preSend(message, channel))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("solo lectura");
    }

    @Test
    @DisplayName("Debe permitir SUBSCRIBE a colas privadas del usuario y al canal admin solo para administradores")
    void testSubscribeAllowedQueuesAndAdminTopic() {
        StompPrincipal adminPrincipal = new StompPrincipal(
                "admin-1", "app_panaderia_123", "admin",
                Set.of(new SimpleGrantedAuthority("ROLE_ADMIN")),
                Instant.now().plusSeconds(300));

        for (String dest : List.of(
                "/user/queue/notifications",
                "/user/queue/badge-count",
                "/topic/tenants.app_panaderia_123.admin")) {
            StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
            accessor.setDestination(dest);
            accessor.setSessionId("sess-admin");
            accessor.setUser(adminPrincipal);
            Message<?> msg = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
            assertThat(interceptor.preSend(msg, channel)).isNotNull();
        }
    }

    @Test
    @DisplayName("Debe bloquear SUBSCRIBE al canal admin para usuarios no administradores")
    void testSubscribeAdminTopicDeniedForResident() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/topic/tenants.app_panaderia_123.admin");
        accessor.setUser(new StompPrincipal("user-1", "app_panaderia_123", "user1", Set.of()));
        Message<?> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThatThrownBy(() -> interceptor.preSend(message, channel))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("permisos administrativos");
    }

    @Test
    @DisplayName("Debe bloquear por deny-by-default suscripciones a otros usuarios o destinos no permitidos")
    void testSubscribeDisallowedDestinationsDenied() {
        StompPrincipal principal = new StompPrincipal("user-1", "app_panaderia_123", "user1", Set.of());

        for (String dest : List.of("/user/otro-user/queue/notifications", "/topic/public", "/queue/internal")) {
            StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
            accessor.setDestination(dest);
            accessor.setUser(principal);
            Message<?> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

            assertThatThrownBy(() -> interceptor.preSend(message, channel))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("no permitido");
        }
    }

    @Test
    @DisplayName("Debe rechazar SUBSCRIBE si el token JWT de la sesión ya expiró")
    void testSubscribeWithExpiredTokenDenied() {
        StompPrincipal expiredPrincipal = new StompPrincipal(
                "user-1", "app_panaderia_123", "user1", Set.of(),
                Instant.now().minusSeconds(10));

        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/user/queue/notifications");
        accessor.setUser(expiredPrincipal);
        Message<?> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThatThrownBy(() -> interceptor.preSend(message, channel))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("expirado");
    }

    @Test
    @DisplayName("Debe limitar suscripciones a 6 por sesión y liberar el contador en DISCONNECT")
    void testSubscriptionQuotaAndDisconnectCleanup() {
        StompPrincipal principal = new StompPrincipal(
                "user-1", "app_panaderia_123", "user1", Set.of(),
                Instant.now().plusSeconds(300));

        for (int i = 0; i < 6; i++) {
            StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
            accessor.setDestination("/user/queue/notifications");
            accessor.setSessionId("sess-limit");
            accessor.setUser(principal);
            interceptor.preSend(MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders()), channel);
        }

        StompHeaderAccessor seventh = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        seventh.setDestination("/user/queue/badge-count");
        seventh.setSessionId("sess-limit");
        seventh.setUser(principal);
        assertThatThrownBy(() -> interceptor.preSend(
                MessageBuilder.createMessage(new byte[0], seventh.getMessageHeaders()), channel))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("límite máximo de suscripciones");

        StompHeaderAccessor disconnect = StompHeaderAccessor.create(StompCommand.DISCONNECT);
        disconnect.setSessionId("sess-limit");
        disconnect.setUser(principal);
        interceptor.preSend(MessageBuilder.createMessage(new byte[0], disconnect.getMessageHeaders()), channel);

        assertThat(interceptor.preSend(
                MessageBuilder.createMessage(new byte[0], seventh.getMessageHeaders()), channel)).isNotNull();
    }

    @Test
    @DisplayName("Debe rechazar SUBSCRIBE si el jti fue revocado en blacklist Redis tras CONNECT")
    void testSubscribeWithRevokedJwtIsRejected() {
        StompPrincipal principal = new StompPrincipal(
                "user-1", "app_panaderia_123", "user1", Set.of(),
                Instant.now().plusSeconds(300), "jti-revocado", null);

        when(jwtBlacklistService.isRevokedByJtiOrHash("jti-revocado", null)).thenReturn(true);

        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        accessor.setDestination("/user/queue/notifications");
        accessor.setUser(principal);
        Message<?> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThatThrownBy(() -> interceptor.preSend(message, channel))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("revocada");
    }
}
