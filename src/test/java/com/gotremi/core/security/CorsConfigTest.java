package com.gotremi.core.security;

import com.gotremi.core.config.CorsProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CorsConfigTest {

    @Test
    @DisplayName("Debe construir CorsConfiguration con propiedades externalizadas y validar patrones de origen como http://*.localhost:*")
    void shouldBuildCorsConfigurationFromPropertiesAndSupportWildcardSubdomains() {
        CorsProperties properties = new CorsProperties();
        properties.setAllowedOrigins(List.of(
                "http://localhost:4200",
                "http://*.localhost:*",
                "http://*.localtest.me:*",
                "https://*.gotremi.com"
        ));
        properties.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        properties.setAllowedHeaders(List.of("Authorization", "Content-Type", "x-client-id"));
        properties.setExposedHeaders(List.of("Authorization", "Content-Disposition"));
        properties.setAllowCredentials(true);
        properties.setMaxAgeSeconds(3600L);

        SecurityConfig securityConfig = new SecurityConfig(null, null, null, properties);
        CorsConfigurationSource source = securityConfig.corsConfigurationSource();

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/v1/core/files/upload");
        CorsConfiguration config = source.getCorsConfiguration(request);

        assertNotNull(config);
        assertEquals(4, config.getAllowedOriginPatterns().size());
        assertEquals(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"), config.getAllowedMethods());
        assertTrue(config.getAllowedHeaders().contains("x-client-id"));
        assertTrue(config.getExposedHeaders().contains("Content-Disposition"));
        assertTrue(Boolean.TRUE.equals(config.getAllowCredentials()));
        assertEquals(3600L, config.getMaxAge());

        // Validar resolución de origen con subdominio (ej: Angular frontend en http://admon.localhost:4200)
        String allowed = config.checkOrigin("http://admon.localhost:4200");
        assertEquals("http://admon.localhost:4200", allowed);

        String allowedProduction = config.checkOrigin("https://app.gotremi.com");
        assertEquals("https://app.gotremi.com", allowedProduction);
    }
}
