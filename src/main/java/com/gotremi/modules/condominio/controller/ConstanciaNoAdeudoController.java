package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.modules.condominio.dto.ConstanciaConfigDTO;
import com.gotremi.modules.condominio.dto.ConstanciaFirmanteDTO;
import com.gotremi.modules.condominio.dto.ConstanciaNoAdeudoResponseDTO;
import com.gotremi.modules.condominio.dto.ConstanciaResolucionDTO;
import com.gotremi.modules.condominio.dto.ConstanciaSolicitudRequestDTO;
import com.gotremi.modules.condominio.enums.EstatusConstanciaNoAdeudo;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.service.ConstanciaNoAdeudoService;
import com.gotremi.modules.condominio.util.TenantSecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/condominio/constancias-no-adeudo")
@RequiredArgsConstructor
@Tag(name = "Constancias de No Adeudo", description = "Gestión dinámica de Constancias de No Adeudo, firmantes de Mesa Directiva, aprobación, cobro opcional y PDF con QR")
public class ConstanciaNoAdeudoController {

        public static final String FIELD_CREATED_AT = "createdAt";

        private static final Set<String> CAMPOS_ORDEN_VALIDOS = Set.of(
                        FIELD_CREATED_AT,
                        "fechaEmision",
                        "fechaCorte",
                        "estatus",
                        "folio");

        private static final Set<String> ADMIN_READ_AUTHORITIES = Set.of(
                        "admin_constancias:read",
                        "admin_constancias:create",
                        "admin_constancias:update",
                        "admin_constancias:delete");

        private static final Set<String> ADMIN_WRITE_AUTHORITIES = Set.of(
                        "admin_constancias:create",
                        "admin_constancias:update",
                        "admin_constancias:delete");

        private static final Set<String> ADMIN_DELETE_AUTHORITIES = Set.of(
                        "admin_constancias:delete");

        private final ConstanciaNoAdeudoService constanciaService;

        // ========================================================================
        // CONFIGURACIÓN Y PLANTILLA EDITABLE (ADMIN)
        // ========================================================================

        @GetMapping("/config")
        @PreAuthorize("hasAuthority('admin_constancias:read') or hasAuthority('admin_constancias:update')")
        @Operation(summary = "Consultar configuración legal, plantilla editable y placeholders de Constancia de No Adeudo", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<ConstanciaConfigDTO>> obtenerConfiguracion(
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                ConstanciaConfigDTO response = constanciaService.obtenerConfiguracion(tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_CONSTANCIA.getCodError(),
                                "Configuración de constancia recuperada exitosamente."));
        }

        @PutMapping("/config")
        @PreAuthorize("hasAuthority('admin_constancias:update')")
        @Operation(summary = "Crear o actualizar configuración legal, texto editable y costo de expedición", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<ConstanciaConfigDTO>> guardarConfiguracion(
                        @Valid @RequestBody ConstanciaConfigDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                ConstanciaConfigDTO response = constanciaService.guardarConfiguracion(requestDTO, tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_CONSTANCIA.getCodError(),
                                "Configuración de constancia guardada exitosamente."));
        }

        // ========================================================================
        // CATÁLOGO DE FIRMANTES (MESA DIRECTIVA)
        // ========================================================================

        @GetMapping("/firmantes")
        @PreAuthorize("hasAuthority('admin_constancias:read') or hasAuthority('admin_constancias:create') or hasAuthority('admin_constancias:update')")
        @Operation(summary = "Listar firmantes autorizados de la Mesa Directiva", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<List<ConstanciaFirmanteDTO>>> listarFirmantes(
                        @RequestParam(name = "soloActivos", required = false) Boolean soloActivos,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                boolean filtrarActivos = Boolean.TRUE.equals(soloActivos);

                List<ConstanciaFirmanteDTO> response = constanciaService.listarFirmantes(tenantId, filtrarActivos);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_CONSTANCIA.getCodError(),
                                "Firmantes recuperados exitosamente."));
        }

        @PostMapping("/firmantes")
        @PreAuthorize("hasAuthority('admin_constancias:create')")
        @Operation(summary = "Registrar firmante autorizado de Mesa Directiva (con firma escaneada opcional)", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<ConstanciaFirmanteDTO>> crearFirmante(
                        @Valid @RequestBody ConstanciaFirmanteDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                ConstanciaFirmanteDTO response = constanciaService.crearFirmante(requestDTO, tenantId, usuarioId);

                return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                                response,
                                CondominioErrorCode.SUCCESS_CONSTANCIA.getCodError(),
                                "Firmante registrado exitosamente."));
        }

        @PutMapping("/firmantes/{firmanteId}")
        @PreAuthorize("hasAuthority('admin_constancias:update')")
        @Operation(summary = "Actualizar firmante autorizado y limpiar firma anterior en Storage si cambió", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<ConstanciaFirmanteDTO>> actualizarFirmante(
                        @PathVariable UUID firmanteId,
                        @Valid @RequestBody ConstanciaFirmanteDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                String clientIp = extractClientIp(request);

                ConstanciaFirmanteDTO response = constanciaService.actualizarFirmante(
                                firmanteId, requestDTO, tenantId, usuarioId, clientIp);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_CONSTANCIA.getCodError(),
                                "Firmante actualizado exitosamente."));
        }

        @DeleteMapping("/firmantes/{firmanteId}")
        @PreAuthorize("hasAuthority('admin_constancias:delete')")
        @Operation(summary = "Desactivar firmante autorizado y purgar imagen de firma en Storage", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Void>> eliminarFirmante(
                        @PathVariable UUID firmanteId,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                String clientIp = extractClientIp(request);

                constanciaService.eliminarFirmante(firmanteId, tenantId, usuarioId, clientIp);

                return ResponseEntity.ok(ApiResponse.success(
                                null,
                                CondominioErrorCode.SUCCESS_CONSTANCIA.getCodError(),
                                "Firmante desactivado exitosamente."));
        }

        // ========================================================================
        // WORKFLOW DE SOLICITUD, RESOLUCIÓN, CONSULTAS Y DESCARGA PDF
        // ========================================================================

        @PostMapping
        @PreAuthorize("hasAuthority('constancias:create') or hasAuthority('admin_constancias:create')")
        @Operation(summary = "Solicitar Constancia de No Adeudo para una vivienda (valida saldo $0.00 en tiempo real)", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<ConstanciaNoAdeudoResponseDTO>> solicitarConstancia(
                        @Valid @RequestBody ConstanciaSolicitudRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = esAdminEscritura(authentication);

                ConstanciaNoAdeudoResponseDTO response = constanciaService.solicitarConstancia(
                                requestDTO, tenantId, usuarioId, esAdmin);

                return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                                response,
                                CondominioErrorCode.SUCCESS_CONSTANCIA.getCodError(),
                                "Solicitud de constancia de no adeudo registrada exitosamente."));
        }

        @GetMapping
        @PreAuthorize("hasAuthority('admin_constancias:read') or hasAuthority('admin_constancias:update')")
        @Operation(summary = "Bandeja global administrativa de constancias de no adeudo con filtros avanzados", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<ConstanciaNoAdeudoResponseDTO>>> listarConstanciasGlobal(
                        @RequestParam(name = "search", required = false) String search,
                        @RequestParam(name = "casaId", required = false) UUID casaId,
                        @RequestParam(name = "estatus", required = false) EstatusConstanciaNoAdeudo estatus,
                        @RequestParam(name = "fechaDesde", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde,
                        @RequestParam(name = "fechaHasta", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaHasta,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @RequestParam(name = "sortBy", defaultValue = FIELD_CREATED_AT) String sortBy,
                        @RequestParam(name = "direction", defaultValue = "DESC") String direction,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                boolean esAdminCancelacion = esAdminCancelacion(authentication);
                Pageable pageable = construirPageable(page, size, sortBy, direction);

                Page<ConstanciaNoAdeudoResponseDTO> response = constanciaService.listarConstanciasGlobal(
                                search, casaId, estatus, fechaDesde, fechaHasta, tenantId, esAdminCancelacion, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_CONSTANCIA.getCodError(),
                                CondominioErrorCode.SUCCESS_CONSTANCIA.getDefaultMessage()));
        }

        @GetMapping("/mis-constancias")
        @PreAuthorize("hasAuthority('constancias:read')")
        @Operation(summary = "Listar constancias de las viviendas aprobadas del residente (protegido anti-IDOR)", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<ConstanciaNoAdeudoResponseDTO>>> listarMisConstancias(
                        @RequestParam(name = "casaId", required = false) UUID casaId,
                        @RequestParam(name = "estatus", required = false) EstatusConstanciaNoAdeudo estatus,
                        @RequestParam(name = "fechaDesde", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde,
                        @RequestParam(name = "fechaHasta", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaHasta,
                        @RequestParam(name = "search", required = false) String search,
                        @RequestParam(name = "soloPropias", defaultValue = "false") boolean soloPropias,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @RequestParam(name = "sortBy", defaultValue = FIELD_CREATED_AT) String sortBy,
                        @RequestParam(name = "direction", defaultValue = "DESC") String direction,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = esAdminLectura(authentication);
                Pageable pageable = construirPageable(page, size, sortBy, direction);

                Page<ConstanciaNoAdeudoResponseDTO> response = constanciaService.listarMisConstancias(
                                casaId, estatus, fechaDesde, fechaHasta, search, soloPropias,
                                tenantId, usuarioId, esAdmin, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_CONSTANCIA.getCodError(),
                                "Constancias de vivienda recuperadas exitosamente."));
        }

        @GetMapping("/{id}")
        @PreAuthorize("hasAuthority('constancias:read') or hasAuthority('admin_constancias:read')")
        @Operation(summary = "Consultar detalle de una solicitud o constancia de no adeudo por ID (anti-IDOR)", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<ConstanciaNoAdeudoResponseDTO>> obtenerPorId(
                        @PathVariable UUID id,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdminLectura = esAdminLectura(authentication);
                boolean esAdminCancelacion = esAdminCancelacion(authentication);

                ConstanciaNoAdeudoResponseDTO response = constanciaService.obtenerConstanciaPorId(
                                id, tenantId, usuarioId, esAdminLectura, esAdminCancelacion);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_CONSTANCIA.getCodError(),
                                "Constancia consultada exitosamente."));
        }

        @PutMapping("/{id}/resolver")
        @PreAuthorize("hasAuthority('admin_constancias:update')")
        @Operation(summary = "Aprobar o rechazar constancia seleccionando firmante y propietario legal", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<ConstanciaNoAdeudoResponseDTO>> resolverConstancia(
                        @PathVariable UUID id,
                        @Valid @RequestBody ConstanciaResolucionDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID adminId = TenantSecurityUtils.extractUserId(authentication);

                ConstanciaNoAdeudoResponseDTO response = constanciaService.resolverConstancia(id, requestDTO, tenantId, adminId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_CONSTANCIA.getCodError(),
                                "Solicitud de constancia resuelta exitosamente."));
        }

        @DeleteMapping("/{id}")
        @PreAuthorize("hasAuthority('constancias:delete') or hasAuthority('constancias:create') or hasAuthority('admin_constancias:delete')")
        @Operation(summary = "Cancelar solicitud o constancia", description = "Residente solo su propia solicitud en PENDIENTE_APROBACION; Admin en cualquier estado vigente anulando cargo si aplica", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<ConstanciaNoAdeudoResponseDTO>> cancelarConstancia(
                        @PathVariable UUID id,
                        @RequestParam(name = "motivo", required = false) String motivo,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = esAdminCancelacion(authentication);

                ConstanciaNoAdeudoResponseDTO response = constanciaService.cancelarConstancia(id, motivo, tenantId, usuarioId, esAdmin);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_CONSTANCIA.getCodError(),
                                "Constancia cancelada exitosamente."));
        }

        @PatchMapping("/{id}/cancelar")
        @PreAuthorize("hasAuthority('constancias:delete') or hasAuthority('constancias:create') or hasAuthority('admin_constancias:delete')")
        @Operation(summary = "Cancelar solicitud o constancia (alias PATCH)", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<ConstanciaNoAdeudoResponseDTO>> cancelarConstanciaPatch(
                        @PathVariable UUID id,
                        @RequestParam(name = "motivo", required = false) String motivo,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                return cancelarConstancia(id, motivo, xClientId, authentication, request);
        }

        @GetMapping("/{id}/pdf")
        @PreAuthorize("hasAuthority('constancias:read') or hasAuthority('admin_constancias:read')")
        @Operation(summary = "Descargar o previsualizar PDF oficial con QR (bloquea si superó fechaCorte o si existe adeudo actual)", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<byte[]> descargarPdfConstancia(
                        @PathVariable UUID id,
                        @RequestParam(name = "download", defaultValue = "false") boolean download,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = esAdminLectura(authentication);

                byte[] pdfBytes = constanciaService.generarPdfConstancia(id, tenantId, usuarioId, esAdmin);

                ContentDisposition disposition = (download ? ContentDisposition.attachment() : ContentDisposition.inline())
                                .filename("Constancia_No_Adeudo_" + id + ".pdf", StandardCharsets.UTF_8)
                                .build();

                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_PDF);
                headers.setContentDisposition(disposition);
                headers.setContentLength(pdfBytes.length);
                headers.add("X-Content-Type-Options", "nosniff");

                return new ResponseEntity<>(pdfBytes, headers, HttpStatus.OK);
        }

        private boolean esAdminLectura(Authentication authentication) {
                return tieneAlguno(authentication, ADMIN_READ_AUTHORITIES);
        }

        private boolean esAdminEscritura(Authentication authentication) {
                return tieneAlguno(authentication, ADMIN_WRITE_AUTHORITIES);
        }

        private boolean esAdminCancelacion(Authentication authentication) {
                return tieneAlguno(authentication, ADMIN_DELETE_AUTHORITIES);
        }

        private boolean tieneAlguno(Authentication authentication, Set<String> permitidos) {
                if (authentication == null || authentication.getAuthorities() == null) {
                        return false;
                }
                return authentication.getAuthorities().stream()
                                .anyMatch(a -> permitidos.contains(a.getAuthority()));
        }

        private Pageable construirPageable(int page, int size, String sortBy, String direction) {
                String campo = (sortBy != null && CAMPOS_ORDEN_VALIDOS.contains(sortBy))
                                ? sortBy
                                : FIELD_CREATED_AT;
                Sort.Direction dir = "ASC".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
                return PageRequest.of(
                                Math.max(0, page),
                                Math.min(100, Math.max(1, size)),
                                Sort.by(dir, campo));
        }

        private String extractClientIp(HttpServletRequest request) {
                if (request == null) {
                        return "127.0.0.1";
                }
                String forwarded = request.getHeader("X-Forwarded-For");
                if (forwarded != null && !forwarded.isBlank()) {
                        return forwarded.split(",")[0].trim();
                }
                return request.getRemoteAddr();
        }
}
