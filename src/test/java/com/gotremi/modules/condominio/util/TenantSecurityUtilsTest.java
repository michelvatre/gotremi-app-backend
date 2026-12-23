package com.gotremi.modules.condominio.util;

import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TenantSecurityUtilsTest {

    private Authentication jwtAuth(Map<String, Object> claims) {
        Jwt jwt = new Jwt("token", Instant.now(), Instant.now().plusSeconds(300), Map.of("alg", "RS256"), claims);
        return new UsernamePasswordAuthenticationToken(jwt, "n/a", List.of());
    }

    @Test
    @DisplayName("Debe tomar client_id del JWT cuando no se envía x-client-id")
    void shouldUseJwtClientIdWhenHeaderMissing() {
        Authentication auth = jwtAuth(Map.of("sub", "user-1", "client_id", "app_mallorca1"));
        String tenant = TenantSecurityUtils.extractTenantId(null, auth, new MockHttpServletRequest());
        assertEquals("app_mallorca1", tenant);
    }

    @Test
    @DisplayName("Debe aceptar x-client-id cuando coincide exactamente con el client_id del JWT")
    void shouldAcceptMatchingHeaderAndJwtClientId() {
        Authentication auth = jwtAuth(Map.of("sub", "user-1", "client_id", "app_mallorca1"));
        String tenant = TenantSecurityUtils.extractTenantId(" app_mallorca1 ", auth, new MockHttpServletRequest());
        assertEquals("app_mallorca1", tenant);
    }

    @Test
    @DisplayName("Debe rechazar petición cuando x-client-id no coincide con el client_id del JWT")
    void shouldRejectMismatchedHeaderAndJwtClientId() {
        Authentication auth = jwtAuth(Map.of("sub", "user-1", "client_id", "app_mallorca1"));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("x-client-id", "app_otro_tenant");

        CondominioException ex = assertThrows(CondominioException.class, () ->
                TenantSecurityUtils.extractTenantId(null, auth, request));

        assertEquals(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED, ex.getErrorCode());
    }

    @Test
    @DisplayName("Debe rechazar petición cuando el JWT autenticado no contiene claim de tenant")
    void shouldRejectJwtWithoutTenantClaim() {
        Authentication auth = jwtAuth(Map.of("sub", "user-1"));

        CondominioException ex = assertThrows(CondominioException.class, () ->
                TenantSecurityUtils.extractTenantId("app_mallorca1", auth, new MockHttpServletRequest()));

        assertEquals(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED, ex.getErrorCode());
    }
}
