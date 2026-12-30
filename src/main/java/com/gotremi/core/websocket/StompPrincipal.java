package com.gotremi.core.websocket;

import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;

import java.security.Principal;
import java.time.Instant;
import java.util.Collection;
import java.util.Set;

@Getter
public class StompPrincipal implements Principal {

    private final String name; // usuario_id (sub)
    private final String tenantId; // client_id
    private final String username;
    private final Set<GrantedAuthority> authorities;
    private final Instant tokenExpiresAt;
    private final String jti;
    private final String tokenHash;

    public StompPrincipal(String userId, String tenantId, String username, Collection<? extends GrantedAuthority> authorities) {
        this(userId, tenantId, username, authorities, null, null, null);
    }

    public StompPrincipal(
            String userId,
            String tenantId,
            String username,
            Collection<? extends GrantedAuthority> authorities,
            Instant tokenExpiresAt) {
        this(userId, tenantId, username, authorities, tokenExpiresAt, null, null);
    }

    public StompPrincipal(
            String userId,
            String tenantId,
            String username,
            Collection<? extends GrantedAuthority> authorities,
            Instant tokenExpiresAt,
            String jti,
            String tokenHash) {
        this.name = userId;
        this.tenantId = tenantId;
        this.username = username != null ? username : userId;
        this.authorities = authorities != null ? Set.copyOf(authorities) : Set.of();
        this.tokenExpiresAt = tokenExpiresAt;
        this.jti = jti;
        this.tokenHash = tokenHash;
    }

    public boolean isTokenExpired() {
        return tokenExpiresAt != null && Instant.now().isAfter(tokenExpiresAt);
    }

    @Override
    public String getName() {
        return this.name;
    }
}
