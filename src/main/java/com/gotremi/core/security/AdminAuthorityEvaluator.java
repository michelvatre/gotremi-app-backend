package com.gotremi.core.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;
import java.util.Locale;
import java.util.Set;

/**
 * Evaluador centralizado y estricto de privilegios administrativos.
 * <p>
 * Previene escalaciones de privilegios por coincidencia de subcadenas (por ejemplo,
 * permisos de PROPIETARIO como {@code admin_solicitud_residente:read} que contienen "ADMIN")
 * validando únicamente contra una lista blanca explícita de roles y autoridades administrativas.
 */
public final class AdminAuthorityEvaluator {

    private static final Set<String> ADMIN_EXACT_AUTHORITIES = Set.of(
            "role_admin",
            "admin",
            "role_super_admin",
            "super_admin",
            "condominio:admin",
            "scope_admin",
            "admin_casa:create",
            "admin_casa:update",
            "admin_casa:delete",
            "admin_solicitud_residente:delete",
            "usuarios_roles:assign"
    );

    private AdminAuthorityEvaluator() {
    }

    public static boolean isAdmin(Authentication authentication) {
        if (authentication == null) {
            return false;
        }
        return isAdmin(authentication.getAuthorities());
    }

    public static boolean isAdmin(Collection<? extends GrantedAuthority> authorities) {
        if (authorities == null || authorities.isEmpty()) {
            return false;
        }
        return authorities.stream()
                .map(GrantedAuthority::getAuthority)
                .filter(auth -> auth != null && !auth.isBlank())
                .map(auth -> auth.trim().toLowerCase(Locale.ROOT))
                .anyMatch(ADMIN_EXACT_AUTHORITIES::contains);
    }
}
