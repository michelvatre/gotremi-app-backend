package com.gotremi.modules.condominio.util;

import com.gotremi.core.security.AdminAuthorityEvaluator;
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
        String headerTenant = null;
        if (headerClientId != null && !headerClientId.isBlank()) {
            headerTenant = headerClientId.trim();
        } else if (request != null) {
            String xClientId = request.getHeader("x-client-id");
            if (xClientId != null && !xClientId.isBlank()) {
                headerTenant = xClientId.trim();
            }
        }

        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            String jwtTenant = extractJwtTenantClaim(jwt);
            if (jwtTenant == null || jwtTenant.isBlank()) {
                log.warn("Bloqueo de seguridad: el JWT autenticado no contiene claim client_id/tenant_id.");
                throw new CondominioException(
                        CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED,
                        "El token JWT no contiene el identificador de tenant (client_id).");
            }
            if (headerTenant != null && !jwtTenant.equals(headerTenant)) {
                log.warn("Bloqueo anti-spoofing: x-client-id '{}' no coincide con tenant '{}' del JWT.",
                        headerTenant, jwtTenant);
                throw new CondominioException(
                        CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED,
                        "El header x-client-id no coincide con el tenant autorizado en el token JWT.");
            }
            return jwtTenant;
        }

        return headerTenant != null ? headerTenant : "client-default";
    }

    private static String extractJwtTenantClaim(Jwt jwt) {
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
        return null;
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
        return AdminAuthorityEvaluator.isAdmin(authentication);
    }
}
