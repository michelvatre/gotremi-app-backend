package com.gotremi.core.websocket;

import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;

import java.security.Principal;
import java.util.Collection;
import java.util.Set;

@Getter
public class StompPrincipal implements Principal {

    private final String name; // usuario_id (sub)
    private final String tenantId; // client_id
    private final String username;
    private final Set<GrantedAuthority> authorities;

    public StompPrincipal(String userId, String tenantId, String username, Collection<? extends GrantedAuthority> authorities) {
        this.name = userId;
        this.tenantId = tenantId;
        this.username = username != null ? username : userId;
        this.authorities = authorities != null ? Set.copyOf(authorities) : Set.of();
    }

    @Override
    public String getName() {
        return this.name;
    }
}
