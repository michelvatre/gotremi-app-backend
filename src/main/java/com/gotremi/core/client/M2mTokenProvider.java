package com.gotremi.core.client;

import com.gotremi.core.config.M2mOAuth2Properties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Proveedor de Access Tokens M2M (OAuth2 client_credentials) con caché segura en memoria.
 */
@Slf4j
@Service
public class M2mTokenProvider {

    private static final long EXPIRY_SAFETY_BUFFER_SECONDS = 30L;

    private final M2mOAuth2Properties m2mProperties;
    private final RestClient tokenRestClient;
    private final ReentrantLock lock = new ReentrantLock();

    private volatile String cachedAccessToken;
    private volatile Instant expiresAt = Instant.EPOCH;

    public M2mTokenProvider(
            M2mOAuth2Properties m2mProperties,
            @Value("${app.services.connect-timeout-ms:3000}") int connectTimeoutMs,
            @Value("${app.services.read-timeout-ms:5000}") int readTimeoutMs
    ) {
        this.m2mProperties = m2mProperties;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.tokenRestClient = RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }

    public String getAccessToken() {
        if (!m2mProperties.isConfigured()) {
            throw new IllegalStateException("Las credenciales M2M (client-id / client-secret) no están configuradas.");
        }

        if (isTokenValid()) {
            return cachedAccessToken;
        }

        lock.lock();
        try {
            if (isTokenValid()) {
                return cachedAccessToken;
            }

            log.debug("Paso 1/2 - Solicitando nuevo token M2M (client_credentials) para scope={}.", m2mProperties.getScope());
            String credentials = m2mProperties.getClientId().trim() + ":" + m2mProperties.getClientSecret().trim();
            String basicAuth = Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));

            MultiValueMap<String, String> formBody = new LinkedMultiValueMap<>();
            formBody.add("grant_type", "client_credentials");
            if (m2mProperties.getScope() != null && !m2mProperties.getScope().isBlank()) {
                formBody.add("scope", m2mProperties.getScope().trim());
            }

            Map<String, Object> response = tokenRestClient.post()
                    .uri(m2mProperties.getTokenUri().trim())
                    .header(HttpHeaders.AUTHORIZATION, "Basic " + basicAuth)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(formBody)
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {});

            Object rawToken = response != null ? response.get("access_token") : null;
            if (rawToken == null || rawToken.toString().isBlank()) {
                throw new IllegalStateException("El servidor OAuth2 no devolvió access_token en respuesta client_credentials.");
            }

            String token = rawToken.toString();
            long expiresIn = parseExpiresIn(response.get("expires_in"));
            long ttlSeconds = Math.max(10L, expiresIn - EXPIRY_SAFETY_BUFFER_SECONDS);

            this.cachedAccessToken = token;
            this.expiresAt = Instant.now().plusSeconds(ttlSeconds);

            log.info("Paso 2/2 - Token M2M obtenido y cacheado exitosamente (TTL efectivo={}s).", ttlSeconds);
            return token;
        } finally {
            lock.unlock();
        }
    }

    public void invalidateToken() {
        lock.lock();
        try {
            this.cachedAccessToken = null;
            this.expiresAt = Instant.EPOCH;
            log.debug("Caché de token M2M invalidada para renovación inmediata.");
        } finally {
            lock.unlock();
        }
    }

    private boolean isTokenValid() {
        return cachedAccessToken != null && Instant.now().isBefore(expiresAt);
    }

    private long parseExpiresIn(Object rawExpires) {
        if (rawExpires instanceof Number num) {
            return num.longValue();
        }
        if (rawExpires instanceof String str && !str.isBlank()) {
            try {
                return Long.parseLong(str.trim());
            } catch (NumberFormatException ignored) {
                return 300L;
            }
        }
        return 300L;
    }
}
