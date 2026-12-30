package com.gotremi.core.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Consulta de solo lectura contra la blacklist de JWT revocados publicada por ms-oauth2 en Redis.
 *
 * Optimizada a 1 solo round-trip:
 * - Si el JWT contiene {@code jti}, consulta únicamente {@code oauth:blacklist:jti:<jti>}.
 * - Solo si {@code jti} está ausente, consulta {@code oauth:blacklist:token:<sha256_hex>}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class JwtBlacklistService {

    private final JwtBlacklistProperties properties;
    private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;

    public boolean isRevoked(String jti, String rawTokenValue) {
        if (!properties.isEnabled()) {
            return false;
        }
        String tokenHash = null;
        if (jti == null || jti.isBlank()) {
            if (rawTokenValue == null || rawTokenValue.isBlank()) {
                return false;
            }
            tokenHash = sha256Hex(rawTokenValue);
        }
        return checkRedisKey(jti, tokenHash);
    }

    public boolean isRevokedByJtiOrHash(String jti, String tokenSha256Hex) {
        if (!properties.isEnabled()) {
            return false;
        }
        if ((jti == null || jti.isBlank()) && (tokenSha256Hex == null || tokenSha256Hex.isBlank())) {
            return false;
        }
        return checkRedisKey(jti, tokenSha256Hex);
    }

    private boolean checkRedisKey(String jti, String tokenSha256Hex) {
        String key;
        if (jti != null && !jti.isBlank()) {
            key = properties.getJtiPrefix() + jti.trim();
        } else {
            key = properties.getTokenPrefix() + tokenSha256Hex.trim();
        }

        StringRedisTemplate redisTemplate = redisTemplateProvider.getIfAvailable();
        if (redisTemplate == null) {
            log.error("ALERTA REDIS BLACKLIST: StringRedisTemplate no disponible (failClosed={}).",
                    properties.isFailClosed());
            return properties.isFailClosed();
        }

        try {
            Boolean exists = redisTemplate.hasKey(key);
            return Boolean.TRUE.equals(exists);
        } catch (Exception ex) {
            log.error("ALERTA REDIS BLACKLIST: No se pudo consultar revocación de JWT (failClosed={}): {}",
                    properties.isFailClosed(), ex.getMessage());
            return properties.isFailClosed();
        }
    }

    public String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Algoritmo SHA-256 no disponible en la JVM.", ex);
        }
    }
}
