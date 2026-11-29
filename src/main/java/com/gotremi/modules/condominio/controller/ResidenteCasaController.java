package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.core.response.ErrorNotificationResponse;
import com.gotremi.core.storage.dto.FileDownloadDTO;
import com.gotremi.modules.condominio.dto.AprobacionResidenteRequestDTO;
import com.gotremi.modules.condominio.dto.CasaResponseDTO;
import com.gotremi.modules.condominio.dto.SolicitudResidenteRequestDTO;
import com.gotremi.modules.condominio.dto.UsuarioCasaActualizacionRequestDTO;
import com.gotremi.modules.condominio.dto.UsuarioCasaResponseDTO;
import com.gotremi.modules.condominio.enums.EstatusAprobacion;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.TipoRelacionUsuario;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.service.CasaService;
import com.gotremi.modules.condominio.service.ResidenteWorkflowService;
import com.gotremi.modules.condominio.util.TenantSecurityUtils;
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
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/condominio/residentes")
@RequiredArgsConstructor
@Tag(name = "Condominio - Residentes y Gobernanza", description = "Workflow de vinculación, aprobación dual y gestión de habitantes por casa")
public class ResidenteCasaController {

        public static final String FIELD_CREATED_AT = "createdAt";
        public static final String FIELD_TIPO_RELACION = "tipoRelacion";
        public static final String FIELD_NUMERO_IDENTIFICADOR = "numeroIdentificador";

        private final ResidenteWorkflowService residenteWorkflowService;
        private final CasaService casaService;

        @GetMapping("/casas-disponibles")
        @PreAuthorize("hasAnyAuthority('residente_solicitud_casa:read')")
        @Operation(summary = "Listar catálogo de casas activas para selección (paginado)", description = "Obtiene la lista paginada de casas activas del condominio para combos y scroll infinito en solicitudes de vinculación.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<CasaResponseDTO>>> listarCasasDisponibles(
                        @Parameter(description = "Texto de búsqueda para filtrar por número o calle") @RequestParam(value = "query", required = false) String query,
                        @PageableDefault(size = 15, sort = FIELD_NUMERO_IDENTIFICADOR, direction = Sort.Direction.ASC) Pageable pageable,
                        @Parameter(description = "Tenant ID (opcional)") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                Page<CasaResponseDTO> response = casaService.listarCasasPaginado(tenantId, EstatusCasa.ACTIVA, query,
                                pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_CASA.getCodError(),
                                "Catálogo de casas obtenido exitosamente."));
        }

        @PostMapping("/solicitar")
        @PreAuthorize("hasAuthority('residente_solicitud:create')")
        @Operation(summary = "Solicitar vinculación a una casa", description = "Un usuario solicita vincularse a una unidad residencial de su condominio.", security = @SecurityRequirement(name = "BearerAuth"))
        @ApiResponses({
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Solicitud enviada exitosamente"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos de solicitud inválidos", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class))),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "El usuario ya cuenta con una vinculación o solicitud activa para esta casa", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
        })
        public ResponseEntity<ApiResponse<UsuarioCasaResponseDTO>> solicitarAcceso(
                        @Valid @RequestBody SolicitudResidenteRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID (opcional)") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                UsuarioCasaResponseDTO response = residenteWorkflowService.solicitarVinculacion(requestDTO, tenantId,
                                usuarioId);

                return ResponseEntity
                                .status(HttpStatus.CREATED)
                                .body(ApiResponse.created(
                                                response,
                                                CondominioErrorCode.SUCCESS_VINCULACION.getCodError(),
                                                "Solicitud de vinculación enviada exitosamente. En espera de aprobación."));
        }

        @GetMapping("/solicitudes/{id}")
        @PreAuthorize("hasAuthority('residente_solicitud:read')")
        @Operation(summary = "Consultar detalle de una solicitud o vinculación", description = "Obtiene el detalle completo de una solicitud o habitante por su identificador.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<UsuarioCasaResponseDTO>> obtenerSolicitudPorId(
                        @PathVariable("id") UUID id,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UsuarioCasaResponseDTO response = residenteWorkflowService.obtenerSolicitudPorId(id, tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_VINCULACION.getCodError(),
                                "Detalle de vinculación obtenido exitosamente."));
        }

        @PostMapping("/solicitudes/{id}/resolver")
        @PreAuthorize("hasAuthority('propietario_solicitud_residente:update')")
        @Operation(summary = "Aprobar o rechazar solicitud de vinculación", description = "Permite al dueño principal o a la administración resolver una solicitud pendiente.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<UsuarioCasaResponseDTO>> resolverSolicitud(
                        @PathVariable("id") UUID id,
                        @Valid @RequestBody AprobacionResidenteRequestDTO requestDTO,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioAprobador = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = TenantSecurityUtils.isCondominioAdmin(authentication);

                UsuarioCasaResponseDTO response = residenteWorkflowService.resolverSolicitud(id, requestDTO, tenantId,
                                usuarioAprobador, esAdmin);

                String mensaje = Boolean.TRUE.equals(requestDTO.aprobado())
                                ? "Solicitud de vinculación aprobada exitosamente."
                                : "Solicitud de vinculación rechazada exitosamente.";

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_VINCULACION.getCodError(),
                                mensaje));
        }

        @PostMapping("/solicitudes/{id}/cancelar")
        @PreAuthorize("hasAuthority('residente_solicitud:delete')")
        @Operation(summary = "Cancelar solicitud de vinculación", description = "Permite al solicitante cancelar su propia solicitud pendiente de acceso.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<UsuarioCasaResponseDTO>> cancelarSolicitud(
                        @PathVariable("id") UUID id,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = TenantSecurityUtils.hasAuthority(authentication, "admin_solicitud_residente:delete");

                UsuarioCasaResponseDTO response = residenteWorkflowService.cancelarSolicitud(id, tenantId, usuarioId,
                                esAdmin);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_VINCULACION.getCodError(),
                                "Solicitud de vinculación cancelada exitosamente."));
        }

        @PutMapping("/vinculaciones/{id}")
        @PreAuthorize("hasAuthority('propietario_vinculacion_residente:update')")
        @Operation(summary = "Actualizar relación o datos de habitante", description = "Permite modificar el tipo de relación o comprobante de un habitante.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<UsuarioCasaResponseDTO>> actualizarVinculacion(
                        @PathVariable("id") UUID id,
                        @Valid @RequestBody UsuarioCasaActualizacionRequestDTO requestDTO,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioEjecutor = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = TenantSecurityUtils.isCondominioAdmin(authentication);

                UsuarioCasaResponseDTO response = residenteWorkflowService.actualizarVinculacion(id, requestDTO,
                                tenantId, usuarioEjecutor, esAdmin);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_VINCULACION.getCodError(),
                                "Vinculación de residente actualizada exitosamente."));
        }

        @GetMapping("/solicitudes/pendientes")
        @PreAuthorize("hasAuthority('propietario_solicitud_residente:read')")
        @Operation(summary = "Listar solicitudes de residentes con filtros y búsqueda libre", description = "Consulta las solicitudes de vinculación en el condominio (por defecto PENDIENTE) con soporte para búsqueda libre (query/search por vivienda, solicitante, usuario, correo o teléfono) y filtros por casa, vivienda, solicitante, contacto, estatus, tipo de relación y rango de fechas de solicitud. Los propietarios no administradores solo visualizan solicitudes de sus propias casas.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<UsuarioCasaResponseDTO>>> listarSolicitudesPendientes(
                        @Parameter(description = "Búsqueda de texto libre (filtra por vivienda, nombre del solicitante, username, email, teléfono o tipo de relación)") @RequestParam(value = "search", required = false) String search,
                        @Parameter(description = "Alias de search para búsqueda de texto libre") @RequestParam(value = "query", required = false) String query,
                        @Parameter(description = "UUID de la casa/vivienda específica") @RequestParam(value = "casaId", required = false) UUID casaId,
                        @Parameter(description = "Nombre, número o calle de la vivienda (ej. Casa 41)") @RequestParam(value = "vivienda", required = false) String vivienda,
                        @Parameter(description = "Nombre completo o username del solicitante") @RequestParam(value = "solicitante", required = false) String solicitante,
                        @Parameter(description = "Correo electrónico o teléfono de contacto del solicitante") @RequestParam(value = "contacto", required = false) String contacto,
                        @Parameter(description = "Estatus de la solicitud (default: PENDIENTE)") @RequestParam(value = "estatus", required = false) EstatusAprobacion estatus,
                        @Parameter(description = "Tipo de relación con la vivienda (PROPIETARIO, COPROPIETARIO, INQUILINO, FAMILIAR)") @RequestParam(value = "tipoRelacion", required = false) TipoRelacionUsuario tipoRelacion,
                        @Parameter(description = "Fecha inicial de solicitud (YYYY-MM-DD)") @RequestParam(value = "fechaInicio", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
                        @Parameter(description = "Fecha final de solicitud (YYYY-MM-DD)") @RequestParam(value = "fechaFin", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
                        @PageableDefault(size = 10, sort = FIELD_CREATED_AT, direction = Sort.Direction.DESC) Pageable pageable,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioConsultante = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = TenantSecurityUtils.isCondominioAdmin(authentication);
                String textoBusqueda = (search != null && !search.isBlank()) ? search.trim()
                                : ((query != null && !query.isBlank()) ? query.trim() : null);

                Page<UsuarioCasaResponseDTO> response = residenteWorkflowService.listarSolicitudesPendientes(
                                tenantId,
                                usuarioConsultante,
                                esAdmin,
                                casaId,
                                vivienda,
                                solicitante,
                                contacto,
                                estatus,
                                tipoRelacion,
                                fechaInicio,
                                fechaFin,
                                textoBusqueda,
                                pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_VINCULACION.getCodError(),
                                "Solicitudes pendientes obtenidas exitosamente."));
        }

        @GetMapping("/mis-casas")
        @PreAuthorize("hasAuthority('mi_casa:read')")
        @Operation(summary = "Listar mis casas vinculadas", description = "Obtiene las casas a las que el usuario autenticado tiene acceso o solicitudes en curso con saldo y adeudo.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<UsuarioCasaResponseDTO>>> listarMisCasas(
                        @PageableDefault(size = 10, sort = FIELD_CREATED_AT, direction = Sort.Direction.DESC) Pageable pageable,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                Page<UsuarioCasaResponseDTO> response = residenteWorkflowService.listarMisCasas(tenantId, usuarioId,
                                pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_VINCULACION.getCodError(),
                                "Casas vinculadas obtenidas exitosamente."));
        }

        @PatchMapping("/mis-casas/{vinculacionId}/favorita")
        @PreAuthorize("hasAuthority('mi_casa:read')")
        @Operation(summary = "Marcar casa como favorita", description = "Establece la casa indicada como la favorita/predeterminada del usuario en el condominio, desmarcando cualquier otra.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<UsuarioCasaResponseDTO>> marcarCasaFavorita(
                        @PathVariable("vinculacionId") UUID vinculacionId,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                UsuarioCasaResponseDTO response = residenteWorkflowService.marcarCasaFavorita(vinculacionId, tenantId,
                                usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_VINCULACION.getCodError(),
                                "Casa marcada como favorita exitosamente."));
        }

        @GetMapping("/casas/{casaId}")
        @PreAuthorize("hasAuthority('residente_vinculado_casa:read')")
        @Operation(summary = "Listar habitantes de una casa", description = "Consulta los residentes vinculados a una casa. Por defecto devuelve los activos/aprobados (APROBADO_DUENO, APROBADO_ADMIN). Si se especifica PENDIENTE devuelve pendientes, y con RECHAZADO o REVOCADO devuelve el histórico de solicitudes rechazadas o revocadas.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<UsuarioCasaResponseDTO>>> listarResidentesDeCasa(
                        @PathVariable("casaId") UUID casaId,
                        @RequestParam(value = "estatus", required = false) EstatusAprobacion estatus,
                        @PageableDefault(size = 10, sort = FIELD_TIPO_RELACION, direction = Sort.Direction.ASC) Pageable pageable,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = TenantSecurityUtils.isCondominioAdmin(authentication);

                Page<UsuarioCasaResponseDTO> response = residenteWorkflowService.listarResidentesPorCasa(casaId,
                                estatus, tenantId, usuarioId, esAdmin, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_VINCULACION.getCodError(),
                                "Residentes de la casa obtenidos exitosamente."));
        }

        @DeleteMapping("/vinculaciones/{id}")
        @PreAuthorize("hasAuthority('propietario_vinculacion_residente:delete')")
        @Operation(summary = "Revocar acceso a un residente", description = "Permite al dueño principal o al administrador cancelar la vinculación de un habitante.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Void>> revocarAcceso(
                        @PathVariable("id") UUID id,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioEjecutor = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = TenantSecurityUtils.isCondominioAdmin(authentication);

                residenteWorkflowService.revocarAccesoResidente(id, tenantId, usuarioEjecutor, esAdmin);

                return ResponseEntity.ok(ApiResponse.success(
                                null,
                                CondominioErrorCode.SUCCESS_VINCULACION.getCodError(),
                                "Acceso del residente revocado exitosamente."));
        }

        @GetMapping("/vinculaciones/{id}/documento")
        @PreAuthorize("hasAnyAuthority('propietario_solicitud_residente:read', 'residente_solicitud:read', 'mi_casa:read')")
        @Operation(summary = "Descargar o previsualizar documento privado de acreditación", description = "Obtiene el binario del documento comprobatorio de una solicitud o vinculación validando tenant y ownership (solo Administrador, Propietario principal de la casa o el propio solicitante).", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<byte[]> descargarDocumentoAcreditacion(
                        @PathVariable("id") UUID id,
                        @RequestParam(value = "download", defaultValue = "false") boolean download,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = TenantSecurityUtils.isCondominioAdmin(authentication);
                String clientIp = resolverClientIp(request);

                FileDownloadDTO fileDownload = residenteWorkflowService.descargarDocumentoAcreditacion(
                                id, tenantId, usuarioId, esAdmin, clientIp);

                MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
                if (fileDownload.mimeType() != null && !fileDownload.mimeType().isBlank()) {
                        try {
                                mediaType = MediaType.parseMediaType(fileDownload.mimeType());
                        } catch (Exception ignored) {
                                mediaType = MediaType.APPLICATION_OCTET_STREAM;
                        }
                }

                String filename = (fileDownload.filename() != null && !fileDownload.filename().isBlank())
                                ? fileDownload.filename()
                                : "documento_acreditacion";
                ContentDisposition disposition = ContentDisposition
                                .builder(download ? "attachment" : "inline")
                                .filename(filename, java.nio.charset.StandardCharsets.UTF_8)
                                .build();

                return ResponseEntity.ok()
                                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                                .header("X-Content-Type-Options", "nosniff")
                                .cacheControl(CacheControl.noStore().mustRevalidate())
                                .contentType(mediaType)
                                .body(fileDownload.content());
        }

        private String resolverClientIp(HttpServletRequest request) {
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
