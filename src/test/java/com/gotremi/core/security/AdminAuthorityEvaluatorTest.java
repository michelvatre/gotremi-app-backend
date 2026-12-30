package com.gotremi.core.security;

import com.gotremi.core.websocket.StompPrincipal;
import com.gotremi.core.websocket.TenantChannelInterceptor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class AdminAuthorityEvaluatorTest {

    @Mock
    private JwtDecoder jwtDecoder;

    @Mock
    private JwtAuthoritiesConverter jwtAuthoritiesConverter;

    @Mock
    private MessageChannel messageChannel;

    @Test
    @DisplayName("PROPIETARIO con permisos admin_solicitud_residente:read/approve NO debe considerarse administrador")
    void propietarioConPermisosDeAprobacionNoEsAdmin() {
        Authentication authPropietario = new UsernamePasswordAuthenticationToken(
                "usuarioqa1",
                "n/a",
                List.of(
                        new SimpleGrantedAuthority("ROLE_PROPIETARIO"),
                        new SimpleGrantedAuthority("ROLE_RESIDENTE"),
                        new SimpleGrantedAuthority("admin_solicitud_residente:read"),
                        new SimpleGrantedAuthority("admin_solicitud_residente:approve"),
                        new SimpleGrantedAuthority("admin_solicitud_residente:reject")
                )
        );

        assertFalse(AdminAuthorityEvaluator.isAdmin(authPropietario));
    }

    @Test
    @DisplayName("CAPTURADOR con permisos de agua NO debe considerarse administrador")
    void capturadorNoEsAdmin() {
        Authentication authCapturador = new UsernamePasswordAuthenticationToken(
                "capturador1",
                "n/a",
                List.of(
                        new SimpleGrantedAuthority("ROLE_CAPTURADOR"),
                        new SimpleGrantedAuthority("lectura_agua:create"),
                        new SimpleGrantedAuthority("macro_medidor:create")
                )
        );

        assertFalse(AdminAuthorityEvaluator.isAdmin(authCapturador));
    }

    @Test
    @DisplayName("Roles y authorities administrativos explícitos SÍ deben considerarse administradores")
    void rolesYAuthoritiesAdministrativosSonAdmin() {
        assertTrue(AdminAuthorityEvaluator.isAdmin(List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        assertTrue(AdminAuthorityEvaluator.isAdmin(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))));
        assertTrue(AdminAuthorityEvaluator.isAdmin(List.of(new SimpleGrantedAuthority("CONDOMINIO:ADMIN"))));
        assertTrue(AdminAuthorityEvaluator.isAdmin(List.of(new SimpleGrantedAuthority("admin_casa:create"))));
        assertTrue(AdminAuthorityEvaluator.isAdmin(List.of(new SimpleGrantedAuthority("usuarios_roles:assign"))));
        assertFalse(AdminAuthorityEvaluator.isAdmin((Authentication) null));
    }

    @Test
    @DisplayName("WebSocket: PROPIETARIO debe ser bloqueado al intentar suscribirse a /topic/tenants.{tenant}.admin")
    void websocketBloqueaPropietarioEnCanalAdminYPermiteAdmin() {
        TenantChannelInterceptor interceptor = new TenantChannelInterceptor(jwtDecoder, jwtAuthoritiesConverter, null);

        StompPrincipal propietarioPrincipal = new StompPrincipal(
                "bd621514-02e0-4290-8bb5-177884ce828c",
                "app_mTa42IY_Uucj0Pj8tm-H05",
                "usuarioqa1",
                List.of(
                        new SimpleGrantedAuthority("ROLE_PROPIETARIO"),
                        new SimpleGrantedAuthority("admin_solicitud_residente:read"),
                        new SimpleGrantedAuthority("admin_solicitud_residente:approve")
                )
        );

        StompHeaderAccessor propAccessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        propAccessor.setDestination("/topic/tenants.app_mTa42IY_Uucj0Pj8tm-H05.admin");
        propAccessor.setUser(propietarioPrincipal);
        propAccessor.setSessionId("sess-prop");
        Message<byte[]> propMsg = MessageBuilder.createMessage(new byte[0], propAccessor.getMessageHeaders());

        assertThrows(AccessDeniedException.class, () -> interceptor.preSend(propMsg, messageChannel));

        StompPrincipal adminPrincipal = new StompPrincipal(
                "00000000-0000-0000-0000-000000000001",
                "app_mTa42IY_Uucj0Pj8tm-H05",
                "admin1",
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );

        StompHeaderAccessor adminAccessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        adminAccessor.setDestination("/topic/tenants.app_mTa42IY_Uucj0Pj8tm-H05.admin");
        adminAccessor.setUser(adminPrincipal);
        adminAccessor.setSessionId("sess-admin");
        Message<byte[]> adminMsg = MessageBuilder.createMessage(new byte[0], adminAccessor.getMessageHeaders());

        assertDoesNotThrow(() -> interceptor.preSend(adminMsg, messageChannel));
    }
}
