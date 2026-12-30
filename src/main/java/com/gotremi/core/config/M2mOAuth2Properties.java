package com.gotremi.core.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "app.services.m2m")
public class M2mOAuth2Properties {

    private boolean enabled = true;
    private String tokenUri = "http://localhost:8080/oauth2/token";
    private String clientId = "";
    private String clientSecret = "";
    private String scope = "internal_roles:sync internal_users:lookup";
    private String propietarioRoleIdentifier = "PROPIETARIO";
    private int maxRetries = 2;
    private long retryBackoffMs = 300L;

    public boolean isConfigured() {
        return enabled
                && clientId != null && !clientId.isBlank()
                && clientSecret != null && !clientSecret.isBlank()
                && tokenUri != null && !tokenUri.isBlank();
    }
}
