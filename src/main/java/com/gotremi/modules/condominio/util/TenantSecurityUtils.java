package com.gotremi.modules.condominio.util;

import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.UUID;

@Slf4j
@UtilityClass
public class TenantSecurityUtils {

    public static String extractTenantId(String headerClientId, Authentication authentication, HttpServletRequest request) {
        if (headerClientId != null && !headerClientId.isBlank()) {
            return headerClientId.trim();
        }
        if (request != null) {
            String xClientId = request.getHeader("x-client-id");
            if (xClientId != null && !xClientId.isBlank()) {
                return xClientId.trim();
            }
        }

        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            String clientId = jwt.getClaimAsString("client_id");
            if (clientId != null && !clientId.isBlank()) {
                return clientId.trim();
            }
            String tenantId = jwt.getClaimAsString("tenant_id");
            if (tenantId != null && !tenantId.isBlank()) {
                return tenantId.trim();
            }
            String tenant = jwt.getClaimAsString("tenant");
            if (tenant != null && !tenant.isBlank()) {
                return tenant.trim();
            }
        }

        return "client-default";
    }

    public static UUID extractUserId(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            String sub = jwt.getClaimAsString("sub");
            if (sub != null && !sub.isBlank()) {
                try {
                    return UUID.fromString(sub.trim());
                } catch (IllegalArgumentException e) {
                    log.debug("Claim 'sub' ({}) no es un UUID estándar, intentando claim 'user_id'", sub);
                }
            }
            String userId = jwt.getClaimAsString("user_id");
            if (userId != null && !userId.isBlank()) {
                try {
                    return UUID.fromString(userId.trim());
                } catch (IllegalArgumentException e) {
                    log.debug("Claim 'user_id' ({}) no es un UUID estándar", userId);
                }
            }
        }
        throw new CondominioException(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED, "No se pudo identificar el identificador de usuario en el token JWT.");
    }

    public static String extractUsername(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            String username = jwt.getClaimAsString("username");
            if (username != null && !username.isBlank()) {
                return username.trim();
            }
            String sub = jwt.getClaimAsString("sub");
            if (sub != null && !sub.isBlank()) {
                return sub.trim();
            }
        }
        return authentication != null ? authentication.getName() : "ANONYMOUS";
    }

    public static boolean hasRole(Authentication authentication, String roleName) {
        if (authentication == null) {
            return false;
        }
        String targetRole = roleName.startsWith("ROLE_") ? roleName : "ROLE_" + roleName;
        return authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equalsIgnoreCase(targetRole)
                        || a.getAuthority().equalsIgnoreCase(roleName));
    }

    public static boolean hasAuthority(Authentication authentication, String authority) {
        if (authentication == null || authority == null || authority.isBlank()) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equalsIgnoreCase(authority.trim()));
    }

    public static boolean hasAnyAuthority(Authentication authentication, String... authorities) {
        if (authentication == null || authorities == null || authorities.length == 0) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(a -> java.util.Arrays.stream(authorities)
                        .filter(auth -> auth != null && !auth.isBlank())
                        .anyMatch(auth -> auth.trim().equalsIgnoreCase(a.getAuthority())));
    }

    /**
     * Determina si el usuario autenticado posee privilegios estrictamente administrativos
     * sobre el condominio, diferenciándolo de un residente con rol PROPIETARIO.
     */
    public static boolean isCondominioAdmin(Authentication authentication) {
        if (authentication == null) {
            return false;
        }
        return hasRole(authentication, "ADMIN")
                || hasRole(authentication, "SUPER_ADMIN")
                || hasAnyAuthority(
                        authentication,
                        "admin_casa:create",
                        "admin_casa:update",
                        "admin_casa:delete",
                        "admin_solicitud_residente:delete",
                        "usuarios_roles:assign"
                );
    }
}
