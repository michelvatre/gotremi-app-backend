package com.gotremi.core.security;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "app.security.jwt.blacklist")
public class JwtBlacklistProperties {

    private boolean enabled = false;
    private boolean failClosed = false;
    private String jtiPrefix = "oauth:blacklist:jti:";
    private String tokenPrefix = "oauth:blacklist:token:";
}
