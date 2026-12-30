package com.gotremi.core.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Component
public class JwtAuthoritiesConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private static final String ROLE_SUPER_ADMIN = "ROLE_SUPER_ADMIN";

    private final JwtGrantedAuthoritiesConverter defaultGrantedAuthoritiesConverter = new JwtGrantedAuthoritiesConverter();
    private final String adminAlias;
    private final String adminClientId;

    public JwtAuthoritiesConverter() {
        this("admon", "");
    }

    @Autowired
    public JwtAuthoritiesConverter(
            @Value("${app.security.admin-alias:admon}") String adminAlias,
            @Value("${app.security.admin-client-id:}") String adminClientId) {
        this.adminAlias = adminAlias != null ? adminAlias.trim() : "admon";
        this.adminClientId = adminClientId != null ? adminClientId.trim() : "";
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Set<GrantedAuthority> authorities = new HashSet<>();

        // 1. Extraer scopes estándar del token (SCOPE_read, SCOPE_write, etc.)
        Collection<GrantedAuthority> defaultAuthorities = defaultGrantedAuthoritiesConverter.convert(jwt);
        if (defaultAuthorities != null) {
            authorities.addAll(defaultAuthorities);
        }

        // 2. Extraer roles corporativos (claim "roles"), restringiendo ROLE_SUPER_ADMIN al cliente administrativo
        List<String> roles = jwt.getClaimAsStringList("roles");
        if (roles != null) {
            String clientId = jwt.getClaimAsString("client_id");
            boolean isAdminClient = esClienteAdministrativo(jwt);
            for (String role : roles) {
                if (role == null || role.isBlank()) {
                    continue;
                }
                String normalizedRole = role.startsWith("ROLE_") ? role : "ROLE_" + role;
                if (ROLE_SUPER_ADMIN.equals(normalizedRole) && !isAdminClient) {
                    log.warn("Seguridad JWT: Se omitió ROLE_SUPER_ADMIN para client_id={} (no es cliente administrativo).",
                            clientId);
                    continue;
                }
                authorities.add(new SimpleGrantedAuthority(normalizedRole));
            }
        }

        // 3. Extraer permisos granulares (claim "permissions")
        List<String> permissions = jwt.getClaimAsStringList("permissions");
        if (permissions != null) {
            authorities.addAll(permissions.stream()
                    .map(SimpleGrantedAuthority::new)
                    .collect(Collectors.toSet()));
        }

        return new JwtAuthenticationToken(jwt, authorities, jwt.getClaimAsString("sub"));
    }

    private boolean esClienteAdministrativo(Jwt jwt) {
        String clientId = jwt.getClaimAsString("client_id");
        if (clientId == null || clientId.isBlank()) {
            return false;
        }
        String cleanClientId = clientId.trim();
        if (!adminClientId.isEmpty()) {
            return adminClientId.equals(cleanClientId);
        }
        String appAlias = jwt.getClaimAsString("app_alias");
        if (appAlias != null && !appAlias.isBlank() && adminAlias.equalsIgnoreCase(appAlias.trim())) {
            return true;
        }
        return !adminAlias.isEmpty() && adminAlias.equalsIgnoreCase(cleanClientId);
    }
}
