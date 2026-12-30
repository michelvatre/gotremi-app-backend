package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.core.response.ErrorNotificationResponse;
import com.gotremi.modules.condominio.dto.AmenidadDTO;
import com.gotremi.modules.condominio.dto.AprobacionReservaDTO;
import com.gotremi.modules.condominio.dto.ReservaAmenidadRequestDTO;
import com.gotremi.modules.condominio.dto.ReservaAmenidadResponseDTO;
import com.gotremi.modules.condominio.dto.ReservaCalendarioDTO;
import com.gotremi.modules.condominio.enums.EstatusReserva;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.service.AmenidadService;
import com.gotremi.modules.condominio.util.TenantSecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/condominio/amenidades")
@RequiredArgsConstructor
@Tag(name = "Amenidades y Reservas", description = "Gestión de áreas comunes (Casa Club, Alberca, Asadores) y calendario de reservaciones")
public class AmenidadController {

        public static final String FIELD_CREATED_AT = "createdAt";
        public static final String FIELD_FECHA_EVENTO = "fechaEvento";

        private final AmenidadService amenidadService;

        @PostMapping
        @PreAuthorize("hasAuthority('amenidades:create')")
        @Operation(summary = "Crear nueva amenidad o área común", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<AmenidadDTO>> crearAmenidad(
                        @Valid @RequestBody AmenidadDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                AmenidadDTO response = amenidadService.crearAmenidad(requestDTO, tenantId, usuarioId);

                return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                                response,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                "Amenidad registrada exitosamente."));
        }

        @PutMapping("/{id}")
        @PreAuthorize("hasAuthority('amenidades:update')")
        @Operation(summary = "Actualizar catálogo de amenidad existente", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<AmenidadDTO>> actualizarAmenidad(
                        @PathVariable UUID id,
                        @Valid @RequestBody AmenidadDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                AmenidadDTO response = amenidadService.actualizarAmenidad(id, requestDTO, tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                "Amenidad actualizada exitosamente."));
        }

        @DeleteMapping("/{id}")
        @PreAuthorize("hasAuthority('amenidades:delete')")
        @Operation(summary = "Eliminar o desactivar amenidad", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Void>> eliminarAmenidad(
                        @PathVariable UUID id,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                amenidadService.eliminarAmenidad(id, tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                null,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                "Amenidad eliminada exitosamente."));
        }

        @GetMapping("/{id}")
        @PreAuthorize("hasAuthority('amenidades:read')")
        @Operation(summary = "Consultar amenidad por ID", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<AmenidadDTO>> obtenerAmenidadPorId(
                        @PathVariable UUID id,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                AmenidadDTO response = amenidadService.obtenerAmenidadPorId(id, tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                "Amenidad consultada exitosamente."));
        }

        @GetMapping
        @PreAuthorize("hasAuthority('amenidades:read')")
        @Operation(summary = "Listar amenidades del condominio con filtro de búsqueda y estatus (inactivas solo para Admin)", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<List<AmenidadDTO>>> listarAmenidades(
                        @RequestParam(name = "search", required = false) String search,
                        @RequestParam(name = "incluirInactivas", defaultValue = "false") boolean incluirInactivas,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                boolean esAdmin = esAdministradorAmenidades(authentication);
                boolean soloActivas = !(esAdmin && incluirInactivas);

                List<AmenidadDTO> response = amenidadService.listarAmenidades(soloActivas, search, tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                CondominioErrorCode.SUCCESS_AMENIDAD.getDefaultMessage()));
        }

        @PostMapping("/reservas")
        @PreAuthorize("hasAuthority('reservar_amenidades:create')")
        @Operation(summary = "Solicitar reservación de amenidad (con validación anti-IDOR, fecha futura y traslape)", security = @SecurityRequirement(name = "BearerAuth"))
        @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Reserva solicitada"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Horarios o fecha inválidos / amenidad inactiva", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class))),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Residente sin pertenencia aprobada a la casa", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class))),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Traslape de horario", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
        })
        public ResponseEntity<ApiResponse<ReservaAmenidadResponseDTO>> solicitarReserva(
                        @Valid @RequestBody ReservaAmenidadRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = esAdministradorAmenidades(authentication);

                ReservaAmenidadResponseDTO response = amenidadService.solicitarReserva(
                                requestDTO, tenantId, usuarioId, esAdmin);

                return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                                response,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                "Solicitud de reservación registrada exitosamente."));
        }

        @GetMapping("/reservas")
        @PreAuthorize("hasAuthority('amenidades:update') or hasAuthority('reservar_amenidades:update')")
        @Operation(summary = "Bandeja global paginada de reservaciones del condominio con filtros avanzados (Admin)", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<ReservaAmenidadResponseDTO>>> listarReservasGlobal(
                        @RequestParam(name = "search", required = false) String search,
                        @RequestParam(name = "amenidadId", required = false) UUID amenidadId,
                        @RequestParam(name = "casaId", required = false) UUID casaId,
                        @RequestParam(name = "estatus", required = false) EstatusReserva estatus,
                        @RequestParam(name = "fechaDesde", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde,
                        @RequestParam(name = "fechaHasta", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaHasta,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @RequestParam(name = "sortBy", defaultValue = FIELD_FECHA_EVENTO) String sortBy,
                        @RequestParam(name = "direction", defaultValue = "DESC") String direction,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                Pageable pageable = construirPageableReservas(page, size, sortBy, direction);

                Page<ReservaAmenidadResponseDTO> response = amenidadService.listarReservasGlobal(
                                search, amenidadId, casaId, estatus, fechaDesde, fechaHasta, tenantId, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                CondominioErrorCode.SUCCESS_AMENIDAD.getDefaultMessage()));
        }

        @GetMapping("/calendario")
        @PreAuthorize("hasAuthority('calendario_reservar_amenidades:read')")
        @Operation(summary = "Calendario de ocupación de amenidades para residentes (sin PII, casa, motivo ni montos)", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<ReservaCalendarioDTO>>> listarCalendarioOcupacion(
                        @RequestParam(name = "amenidadId", required = false) UUID amenidadId,
                        @RequestParam(name = "estatus", required = false) EstatusReserva estatus,
                        @RequestParam(name = "fechaDesde", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde,
                        @RequestParam(name = "fechaHasta", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaHasta,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "50") int size,
                        @RequestParam(name = "sortBy", defaultValue = FIELD_FECHA_EVENTO) String sortBy,
                        @RequestParam(name = "direction", defaultValue = "ASC") String direction,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                Pageable pageable = construirPageableReservas(page, size, sortBy, direction);

                Page<ReservaCalendarioDTO> response = amenidadService.listarReservasGlobal(
                                null, amenidadId, null, estatus, fechaDesde, fechaHasta, tenantId, pageable)
                                .map(ReservaCalendarioDTO::fromResponse);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                "Calendario de ocupación consultado exitosamente."));
        }

        @GetMapping("/reservas/{id}")
        @PreAuthorize("hasAuthority('reservar_amenidades:read') or hasAuthority('mis_reservas_amenidades:read') or hasAnyRole('ADMIN', 'SUPER_ADMIN', 'ADMIN_CONDOMINIO', 'RESIDENTE')")
        @Operation(summary = "Consultar detalle de una reservación por ID (protegido anti-IDOR)", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<ReservaAmenidadResponseDTO>> obtenerReservaPorId(
                        @PathVariable UUID id,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = esAdministradorAmenidades(authentication);

                ReservaAmenidadResponseDTO response = amenidadService.obtenerReservaPorId(id, tenantId, usuarioId, esAdmin);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                "Reservación consultada exitosamente."));
        }

        @PutMapping("/reservas/{id}/resolver")
        @PreAuthorize("hasAuthority('reservar_amenidades:update')")
        @Operation(summary = "Aprobar o rechazar reservación con emisión automática de cargo y notificación", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<ReservaAmenidadResponseDTO>> resolverReserva(
                        @PathVariable UUID id,
                        @Valid @RequestBody AprobacionReservaDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                ReservaAmenidadResponseDTO response = amenidadService.resolverReserva(id, requestDTO, tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                "Reservación resuelta exitosamente."));
        }

        @DeleteMapping("/reservas/{id}")
        @PreAuthorize("hasAuthority('reservar_amenidades:delete') or hasAuthority('reservar_amenidades:create')")
        @Operation(summary = "Cancelar reservación de amenidad", description = "Residente solo en PENDIENTE_APROBACION; Admin puede cancelar en PENDIENTE_APROBACION, APROBADA, PAGADA o CONFIRMADA anulando cargo si aplica", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<ReservaAmenidadResponseDTO>> cancelarReserva(
                        @PathVariable UUID id,
                        @RequestParam(name = "motivo", required = false) String motivo,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean puedeGestionarTodo = esAdministradorAmenidades(authentication);

                ReservaAmenidadResponseDTO response = amenidadService.cancelarReserva(
                                id, motivo, tenantId, usuarioId, puedeGestionarTodo);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                "Reservación cancelada exitosamente."));
        }

        @PatchMapping("/reservas/{id}/cancelar")
        @PreAuthorize("hasAuthority('reservar_amenidades:delete') or hasAuthority('reservar_amenidades:create')")
        @Operation(summary = "Cancelar reservación de amenidad (alias PATCH)", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<ReservaAmenidadResponseDTO>> cancelarReservaPatch(
                        @PathVariable UUID id,
                        @RequestParam(name = "motivo", required = false) String motivo,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                return cancelarReserva(id, motivo, xClientId, authentication, request);
        }

        @GetMapping("/reservas/mis-reservas")
        @PreAuthorize("hasAuthority('mis_reservas_amenidades:read')")
        @Operation(summary = "Listar reservaciones de las viviendas aprobadas del usuario autenticado (protegido anti-IDOR)", description = "Por defecto devuelve todas las reservaciones de las viviendas donde el usuario está aprobado; opcionalmente filtrable con soloPropias=true", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<ReservaAmenidadResponseDTO>>> listarMisReservas(
                        @RequestParam(name = "casaId", required = false) UUID casaId,
                        @RequestParam(name = "amenidadId", required = false) UUID amenidadId,
                        @RequestParam(name = "estatus", required = false) EstatusReserva estatus,
                        @RequestParam(name = "fechaDesde", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde,
                        @RequestParam(name = "fechaHasta", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaHasta,
                        @RequestParam(name = "search", required = false) String search,
                        @RequestParam(name = "soloPropias", defaultValue = "false") boolean soloPropias,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @RequestParam(name = "sortBy", defaultValue = FIELD_FECHA_EVENTO) String sortBy,
                        @RequestParam(name = "direction", defaultValue = "DESC") String direction,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = esAdministradorAmenidades(authentication);
                Pageable pageable = construirPageableReservas(page, size, sortBy, direction);

                Page<ReservaAmenidadResponseDTO> response = amenidadService.listarMisReservas(
                                casaId, amenidadId, estatus, fechaDesde, fechaHasta, search, soloPropias,
                                tenantId, usuarioId, esAdmin, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                "Reservaciones de vivienda recuperadas exitosamente."));
        }

        @GetMapping("/reservas/amenidad/{amenidadId}")
        @PreAuthorize("hasAuthority('calendario_reservar_amenidades:read')")
        @Operation(summary = "Listar calendario de reservas de una amenidad con filtros de estatus y rango de fechas", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<ReservaAmenidadResponseDTO>>> listarReservasAmenidad(
                        @PathVariable UUID amenidadId,
                        @RequestParam(name = "estatus", required = false) EstatusReserva estatus,
                        @RequestParam(name = "fechaDesde", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde,
                        @RequestParam(name = "fechaHasta", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaHasta,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @RequestParam(name = "sortBy", defaultValue = FIELD_FECHA_EVENTO) String sortBy,
                        @RequestParam(name = "direction", defaultValue = "DESC") String direction,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                boolean esAdmin = esAdministradorAmenidades(authentication);
                Pageable pageable = construirPageableReservas(page, size, sortBy, direction);

                Page<ReservaAmenidadResponseDTO> response = amenidadService.listarReservasPorAmenidad(
                                amenidadId, estatus, fechaDesde, fechaHasta, tenantId, pageable);

                if (!esAdmin) {
                        response = response.map(this::redactarDatosPrivadosReserva);
                }

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                CondominioErrorCode.SUCCESS_AMENIDAD.getDefaultMessage()));
        }

        @GetMapping("/reservas/casa/{casaId}")
        @PreAuthorize("hasAuthority('casa_reservaciones:read')")
        @Operation(summary = "Listar reservas asociadas a una casa con filtros (protegido anti-IDOR)", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<ReservaAmenidadResponseDTO>>> listarReservasCasa(
                        @PathVariable UUID casaId,
                        @RequestParam(name = "amenidadId", required = false) UUID amenidadId,
                        @RequestParam(name = "estatus", required = false) EstatusReserva estatus,
                        @RequestParam(name = "fechaDesde", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde,
                        @RequestParam(name = "fechaHasta", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaHasta,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @RequestParam(name = "sortBy", defaultValue = FIELD_FECHA_EVENTO) String sortBy,
                        @RequestParam(name = "direction", defaultValue = "DESC") String direction,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = esAdministradorAmenidades(authentication);
                Pageable pageable = construirPageableReservas(page, size, sortBy, direction);

                Page<ReservaAmenidadResponseDTO> response = amenidadService.listarReservasPorCasa(
                                casaId, amenidadId, estatus, fechaDesde, fechaHasta,
                                tenantId, usuarioId, esAdmin, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                "Reservaciones de la casa recuperadas exitosamente."));
        }

        private Pageable construirPageableReservas(int page, int size, String sortBy, String direction) {
                Sort.Direction dir = "ASC".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
                String validSort = resolverCampoOrdenamientoReservas(sortBy);
                return PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(dir, validSort));
        }

        private String resolverCampoOrdenamientoReservas(String sortBy) {
                if (sortBy == null) {
                        return FIELD_FECHA_EVENTO;
                }
                return switch (sortBy) {
                        case FIELD_CREATED_AT -> FIELD_CREATED_AT;
                        case "montoTotal" -> "montoTotal";
                        case "estatus" -> "estatus";
                        case "vivienda", "numeroCasa" -> "casa.numeroIdentificador";
                        case "amenidad", "nombreAmenidad" -> "amenidad.nombre";
                        default -> FIELD_FECHA_EVENTO;
                };
        }

        private ReservaAmenidadResponseDTO redactarDatosPrivadosReserva(ReservaAmenidadResponseDTO dto) {
                if (dto == null) {
                        return null;
                }
                return ReservaAmenidadResponseDTO.builder()
                                .id(dto.getId())
                                .amenidadId(dto.getAmenidadId())
                                .nombreAmenidad(dto.getNombreAmenidad())
                                .fechaEvento(dto.getFechaEvento())
                                .horaInicio(dto.getHoraInicio())
                                .horaFin(dto.getHoraFin())
                                .estatus(dto.getEstatus())
                                .build();
        }

        private boolean esAdministradorAmenidades(Authentication authentication) {
                if (authentication == null) {
                        return false;
                }
                return authentication.getAuthorities().stream()
                                .anyMatch(a -> {
                                        String auth = a.getAuthority();
                                        return "amenidades:create".equalsIgnoreCase(auth)
                                                        || "amenidades:update".equalsIgnoreCase(auth)
                                                        || "amenidades:delete".equalsIgnoreCase(auth)
                                                        || "reservar_amenidades:update".equalsIgnoreCase(auth);
                                });
        }
}
