package com.gotremi.core.notification.controller;

import com.gotremi.core.notification.dto.NotificationDetailDTO;
import com.gotremi.core.notification.dto.NotificationRequestDTO;
import com.gotremi.core.notification.exception.NotificationErrorCode;
import com.gotremi.core.notification.service.NotificationService;
import com.gotremi.core.response.ApiResponse;
import com.gotremi.core.response.ErrorNotificationResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/core/notifications")
@RequiredArgsConstructor
@Tag(name = "Core Notifications", description = "Servicio transversal para emisión, consulta y gestión de notificaciones multi-tenant en tiempo real y diferidas")
public class NotificationController {

    public static final String FIELD_CREATED_AT = "createdAt";

    private final NotificationService notificationService;

    @PostMapping("/send")
    @Operation(summary = "Emitir notificación", description = "Emite una notificación directa a un usuario o broadcast para todo el tenant a través de WebSocket y/o Email.", security = @SecurityRequirement(name = "BearerAuth"))
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Notificación emitida exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Fallo de validación en parámetros", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acceso denegado al tenant", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
    })
    public ResponseEntity<ApiResponse<NotificationDetailDTO>> sendNotification(
            @Valid @RequestBody NotificationRequestDTO requestDTO,
            @Parameter(description = "Identificador de cliente / tenant (opcional, si no se envía se toma del token)") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String tenantId = extractTenantId(xClientId, authentication, request);
        String senderUsername = extractUsername(authentication);

        NotificationDetailDTO response = notificationService.sendNotification(requestDTO, tenantId, senderUsername);
        NotificationErrorCode successCode = Boolean.TRUE.equals(requestDTO.getEsBroadcast())
                ? NotificationErrorCode.SUCCESS_SEND_BROADCAST
                : NotificationErrorCode.SUCCESS_SEND_DIRECT;

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.created(response, successCode.getCodError(), successCode.getDefaultMessage()));
    }

    @GetMapping("/inbox")
    @Operation(summary = "Consultar buzón de notificaciones", description = "Obtiene las notificaciones del usuario autenticado (directas y broadcast de su tenant) de forma paginada.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<Page<NotificationDetailDTO>>> getInbox(
            @RequestParam(value = "soloNoLeidas", defaultValue = "false") boolean soloNoLeidas,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size,
            @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String tenantId = extractTenantId(xClientId, authentication, request);
        String usuarioId = extractUserId(authentication);
        boolean esAdmin = hasAdminRole(authentication);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                Sort.by(Sort.Direction.DESC, FIELD_CREATED_AT));

        Page<NotificationDetailDTO> response = notificationService.getInbox(tenantId, usuarioId, esAdmin, soloNoLeidas,
                pageable);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                NotificationErrorCode.SUCCESS_INBOX_QUERY.getCodError(),
                NotificationErrorCode.SUCCESS_INBOX_QUERY.getDefaultMessage()));
    }

    @PatchMapping("/{id}/read")
    @Operation(summary = "Marcar notificación como leída", description = "Registra la lectura individual de la notificación para el usuario autenticado.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<NotificationDetailDTO>> markAsRead(
            @PathVariable("id") UUID id,
            @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String tenantId = extractTenantId(xClientId, authentication, request);
        String usuarioId = extractUserId(authentication);
        boolean esAdmin = hasAdminRole(authentication);

        NotificationDetailDTO response = notificationService.markAsRead(id, tenantId, usuarioId, esAdmin);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                NotificationErrorCode.SUCCESS_MARK_READ.getCodError(),
                NotificationErrorCode.SUCCESS_MARK_READ.getDefaultMessage()));
    }

    @PatchMapping("/read-all")
    @Operation(summary = "Marcar todas como leídas", description = "Marca como leídas todas las notificaciones pendientes del usuario en su tenant.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<Map<String, Object>>> markAllAsRead(
            @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String tenantId = extractTenantId(xClientId, authentication, request);
        String usuarioId = extractUserId(authentication);
        boolean esAdmin = hasAdminRole(authentication);

        long count = notificationService.markAllAsRead(tenantId, usuarioId, esAdmin);

        return ResponseEntity.ok(ApiResponse.success(
                Map.of("marcadasLeidas", count, "unreadCount", 0),
                NotificationErrorCode.SUCCESS_MARK_ALL_READ.getCodError(),
                NotificationErrorCode.SUCCESS_MARK_ALL_READ.getDefaultMessage()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Descartar notificación", description = "Oculta o descarta la notificación del buzón personal del usuario sin afectar a los demás usuarios.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<Map<String, Object>>> dismissNotification(
            @PathVariable("id") UUID id,
            @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String tenantId = extractTenantId(xClientId, authentication, request);
        String usuarioId = extractUserId(authentication);

        notificationService.dismissNotification(id, tenantId, usuarioId);

        return ResponseEntity.ok(ApiResponse.success(
                Map.of("id", id, "descartada", true),
                NotificationErrorCode.SUCCESS_DISMISS.getCodError(),
                NotificationErrorCode.SUCCESS_DISMISS.getDefaultMessage()));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Consultar total de notificaciones no leídas", description = "Obtiene el conteo de notificaciones pendientes de lectura para la insignia (badge).", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<Map<String, Object>>> getUnreadCount(
            @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String tenantId = extractTenantId(xClientId, authentication, request);
        String usuarioId = extractUserId(authentication);
        boolean esAdmin = hasAdminRole(authentication);

        long count = notificationService.getUnreadCount(tenantId, usuarioId, esAdmin);

        return ResponseEntity.ok(ApiResponse.success(
                Map.of("unreadCount", count),
                NotificationErrorCode.SUCCESS_UNREAD_COUNT.getCodError(),
                NotificationErrorCode.SUCCESS_UNREAD_COUNT.getDefaultMessage()));
    }

    private boolean hasAdminRole(Authentication authentication) {
        if (authentication == null || authentication.getAuthorities() == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(a -> {
                    String auth = a.getAuthority().toUpperCase();
                    return auth.contains("ADMIN") || auth.startsWith("ROLE_ADMIN") || auth.contains("CONDOMINIO:ADMIN");
                });
    }

    private String extractUserId(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            String sub = jwt.getClaimAsString("sub");
            if (sub != null && !sub.isBlank()) {
                return sub.trim();
            }
        }
        return authentication != null ? authentication.getName() : "ANONYMOUS";
    }

    private String extractUsername(Authentication authentication) {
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
        return authentication != null ? authentication.getName() : "SYSTEM";
    }

    private String extractTenantId(String headerClientId, Authentication authentication, HttpServletRequest request) {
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
}
