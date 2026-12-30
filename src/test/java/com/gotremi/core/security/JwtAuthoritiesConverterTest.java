package com.gotremi.core.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class JwtAuthoritiesConverterTest {

    private JwtAuthoritiesConverter converter;

    @BeforeEach
    void setUp() {
        converter = new JwtAuthoritiesConverter();
    }

    @Test
    @DisplayName("Debe extraer correctamente roles, authorities y permissions del JWT")
    void shouldExtractRolesAuthoritiesAndPermissions() {
        Jwt jwt = Jwt.withTokenValue("mock-token")
                .header("alg", "none")
                .claim("sub", "b9fcf72b-3b04-4c51-8ee5-fb8fd66d128b")
                .claim("client_id", "app_mTa42IY_Uucj0Pj8tm-H05")
                .claim("roles", List.of("ADMIN", "RESIDENTE"))
                .claim("permissions", List.of("admin_casa:create", "admin_casa:update", "admin_casa:read"))
                .claim("scope", "openid profile email")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();

        AbstractAuthenticationToken authentication = converter.convert(jwt);

        assertNotNull(authentication);
        Set<String> authorityStrings = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        // Roles con prefijo ROLE_
        assertTrue(authorityStrings.contains("ROLE_ADMIN"));
        assertTrue(authorityStrings.contains("ROLE_RESIDENTE"));

        // Permissions granulares
        assertTrue(authorityStrings.contains("admin_casa:create"));
        assertTrue(authorityStrings.contains("admin_casa:update"));
        assertTrue(authorityStrings.contains("admin_casa:read"));

        // Scopes estándar
        assertTrue(authorityStrings.contains("SCOPE_openid"));
        assertTrue(authorityStrings.contains("SCOPE_profile"));
        assertTrue(authorityStrings.contains("SCOPE_email"));
    }

    @Test
    @DisplayName("No debe otorgar ROLE_SUPER_ADMIN cuando client_id pertenece a un condominio")
    void shouldStripSuperAdminForNonAdminClient() {
        Jwt jwt = Jwt.withTokenValue("mock-token")
                .header("alg", "none")
                .claim("sub", "b9fcf72b-3b04-4c51-8ee5-fb8fd66d128b")
                .claim("client_id", "app_mTa42IY_Uucj0Pj8tm-H05")
                .claim("roles", List.of("SUPER_ADMIN", "ADMIN"))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();

        AbstractAuthenticationToken authentication = converter.convert(jwt);
        Set<String> authorityStrings = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        assertFalse(authorityStrings.contains("ROLE_SUPER_ADMIN"));
        assertTrue(authorityStrings.contains("ROLE_ADMIN"));
    }

    @Test
    @DisplayName("Debe otorgar ROLE_SUPER_ADMIN cuando client_id coincide con el cliente administrativo configurado")
    void shouldKeepSuperAdminForConfiguredAdminClientId() {
        JwtAuthoritiesConverter adminConverter = new JwtAuthoritiesConverter("admon", "app_admin_123");
        Jwt jwt = Jwt.withTokenValue("mock-token")
                .header("alg", "none")
                .claim("sub", "b9fcf72b-3b04-4c51-8ee5-fb8fd66d128b")
                .claim("client_id", "app_admin_123")
                .claim("roles", List.of("SUPER_ADMIN"))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();

        AbstractAuthenticationToken authentication = adminConverter.convert(jwt);
        Set<String> authorityStrings = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        assertTrue(authorityStrings.contains("ROLE_SUPER_ADMIN"));
    }

    @Test
    @DisplayName("Debe otorgar ROLE_SUPER_ADMIN por app_alias administrativo cuando adminClientId está vacío")
    void shouldKeepSuperAdminForAdminAliasWhenClientIdNotPinned() {
        Jwt jwt = Jwt.withTokenValue("mock-token")
                .header("alg", "none")
                .claim("sub", "b9fcf72b-3b04-4c51-8ee5-fb8fd66d128b")
                .claim("client_id", "app_admon_runtime")
                .claim("app_alias", "admon")
                .claim("roles", List.of("SUPER_ADMIN"))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();

        AbstractAuthenticationToken authentication = converter.convert(jwt);
        Set<String> authorityStrings = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        assertTrue(authorityStrings.contains("ROLE_SUPER_ADMIN"));
    }
}
