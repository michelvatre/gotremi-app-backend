package com.gotremi.core.notification;

import com.gotremi.core.notification.exception.NotificationException;
import com.gotremi.core.security.JwtAuthoritiesConverter;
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
}
