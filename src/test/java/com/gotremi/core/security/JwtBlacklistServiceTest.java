package com.gotremi.core.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtBlacklistServiceTest {

    @Mock
    private ObjectProvider<StringRedisTemplate> redisTemplateProvider;

    @Mock
    private StringRedisTemplate redisTemplate;

    private JwtBlacklistProperties properties;
    private JwtBlacklistService service;
    private JwtBlacklistValidator validator;

    @BeforeEach
    void setUp() {
        properties = new JwtBlacklistProperties();
        properties.setEnabled(true);
        properties.setFailClosed(false);
        service = new JwtBlacklistService(properties, redisTemplateProvider);
        validator = new JwtBlacklistValidator(service);
    }

    @Test
    @DisplayName("Debe rechazar JWT cuando su jti está en blacklist (1 solo round-trip a Redis)")
    void shouldRejectRevokedJtiWithSingleRoundTrip() {
        when(redisTemplateProvider.getIfAvailable()).thenReturn(redisTemplate);
        when(redisTemplate.hasKey("oauth:blacklist:jti:jti-123")).thenReturn(true);

        Jwt jwt = Jwt.withTokenValue("raw-jwt-token")
                .header("alg", "RS256")
                .jti("jti-123")
                .subject("user-1")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();

        OAuth2TokenValidatorResult result = validator.validate(jwt);

        assertTrue(result.hasErrors());
        assertEquals("invalid_token", result.getErrors().iterator().next().getErrorCode());
        verify(redisTemplate, times(1)).hasKey("oauth:blacklist:jti:jti-123");
        verifyNoMoreInteractions(redisTemplate);
    }

    @Test
    @DisplayName("Debe aceptar JWT vigente cuando su jti no está en blacklist sin consultar fallback token")
    void shouldAcceptValidJtiWithoutTokenHashFallback() {
        when(redisTemplateProvider.getIfAvailable()).thenReturn(redisTemplate);
        when(redisTemplate.hasKey("oauth:blacklist:jti:jti-ok")).thenReturn(false);

        Jwt jwt = Jwt.withTokenValue("raw-jwt-token")
                .header("alg", "RS256")
                .jti("jti-ok")
                .subject("user-1")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();

        OAuth2TokenValidatorResult result = validator.validate(jwt);

        assertFalse(result.hasErrors());
        verify(redisTemplate, times(1)).hasKey("oauth:blacklist:jti:jti-ok");
        verifyNoMoreInteractions(redisTemplate);
    }

    @Test
    @DisplayName("Debe usar fallback oauth:blacklist:token:<sha256_hex> cuando jti es nulo")
    void shouldFallbackToTokenHashWhenJtiIsMissing() {
        String rawToken = "header.payload.signature";
        String expectedKey = "oauth:blacklist:token:" + service.sha256Hex(rawToken);
        when(redisTemplateProvider.getIfAvailable()).thenReturn(redisTemplate);
        when(redisTemplate.hasKey(expectedKey)).thenReturn(true);

        assertTrue(service.isRevoked(null, rawToken));
        verify(redisTemplate, times(1)).hasKey(expectedKey);
    }

    @Test
    @DisplayName("Ante error de Redis debe respetar la política fail-closed configurada")
    void shouldRespectFailClosedPolicyOnRedisFailure() {
        when(redisTemplateProvider.getIfAvailable()).thenReturn(redisTemplate);
        when(redisTemplate.hasKey(anyString())).thenThrow(new RedisConnectionFailureException("Redis down"));

        properties.setFailClosed(false);
        assertFalse(service.isRevoked("jti-1", "raw-token"));

        properties.setFailClosed(true);
        assertTrue(service.isRevoked("jti-1", "raw-token"));
    }

    @Test
    @DisplayName("Cuando la blacklist está deshabilitada no debe realizar consultas a Redis")
    void shouldSkipRedisWhenDisabled() {
        properties.setEnabled(false);

        assertFalse(service.isRevoked("jti-1", "raw-token"));
        verifyNoInteractions(redisTemplateProvider, redisTemplate);
    }
}
