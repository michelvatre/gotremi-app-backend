package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.core.response.ErrorNotificationResponse;
import com.gotremi.modules.condominio.dto.AmenidadDTO;
import com.gotremi.modules.condominio.dto.AprobacionReservaDTO;
import com.gotremi.modules.condominio.dto.ReservaAmenidadRequestDTO;
import com.gotremi.modules.condominio.dto.ReservaAmenidadResponseDTO;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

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
        @Operation(summary = "Listar amenidades activas disponibles para reserva", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<List<AmenidadDTO>>> listarAmenidadesActivas(
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                List<AmenidadDTO> response = amenidadService.listarAmenidadesActivas(tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                CondominioErrorCode.SUCCESS_AMENIDAD.getDefaultMessage()));
        }

        @PostMapping("/reservas")
        @PreAuthorize("hasAuthority('reservar_amenidades:create')")
        @Operation(summary = "Solicitar reservación de amenidad (con validación de traslape)", security = @SecurityRequirement(name = "BearerAuth"))
        @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Reserva solicitada"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Horarios inválidos o amenidad inactiva", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class))),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Traslape de horario", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
        })
        public ResponseEntity<ApiResponse<ReservaAmenidadResponseDTO>> solicitarReserva(
                        @Valid @RequestBody ReservaAmenidadRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                ReservaAmenidadResponseDTO response = amenidadService.solicitarReserva(requestDTO, tenantId, usuarioId);

                return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                                response,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                "Solicitud de reservación registrada exitosamente."));
        }

        @GetMapping("/reservas/{id}")
        @PreAuthorize("hasAuthority('reservar_amenidades:read') or hasAuthority('mis_reservas_amenidades:read') or hasAnyRole('ADMIN', 'SUPER_ADMIN', 'ADMIN_CONDOMINIO', 'RESIDENTE')")
        @Operation(summary = "Consultar detalle de una reservación por ID", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<ReservaAmenidadResponseDTO>> obtenerReservaPorId(
                        @PathVariable UUID id,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                ReservaAmenidadResponseDTO response = amenidadService.obtenerReservaPorId(id, tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                "Reservación consultada exitosamente."));
        }

        @PutMapping("/reservas/{id}/resolver")
        @PreAuthorize("hasAuthority('reservar_amenidades:update')")
        @Operation(summary = "Aprobar o rechazar reservación con emisión automática de cargo si aplica costo", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<ReservaAmenidadResponseDTO>> resolverReserva(
                        @PathVariable UUID id,
                        @Valid @RequestBody AprobacionReservaDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                ReservaAmenidadResponseDTO response = amenidadService.resolverReserva(id, requestDTO, tenantId,
                                usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                "Reservación resuelta exitosamente."));
        }

        @DeleteMapping("/reservas/{id}")
        @PreAuthorize("hasAuthority('reservar_amenidades:delete')")
        @Operation(summary = "Cancelar reservación de amenidad", description = "Permite al residente desistir o cancelar su reservación o al administrador cancelarla", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<ReservaAmenidadResponseDTO>> cancelarReserva(
                        @PathVariable UUID id,
                        @RequestParam(name = "motivo", required = false) String motivo,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean puedeGestionarTodo = authentication != null && authentication.getAuthorities().stream()
                                .anyMatch(a -> a.getAuthority().equalsIgnoreCase("reservar_amenidades:delete"));

                ReservaAmenidadResponseDTO response = amenidadService.cancelarReserva(id, motivo, tenantId, usuarioId,
                                puedeGestionarTodo);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                "Reservación cancelada exitosamente."));
        }

        @PatchMapping("/reservas/{id}/cancelar")
        @PreAuthorize("hasAuthority('reservar_amenidades:delete')")
        @Operation(summary = "Cancelar reservación de amenidad (alias PATCH)", description = "Permite al solicitante o administración cancelar la reservación", security = @SecurityRequirement(name = "BearerAuth"))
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
        @Operation(summary = "Listar reservaciones solicitadas por el usuario autenticado", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<ReservaAmenidadResponseDTO>>> listarMisReservas(
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(Sort.Direction.DESC, FIELD_FECHA_EVENTO));

                Page<ReservaAmenidadResponseDTO> response = amenidadService.listarMisReservas(tenantId, usuarioId,
                                pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                "Reservaciones del usuario recuperadas exitosamente."));
        }

        @GetMapping("/reservas/amenidad/{amenidadId}")
        @PreAuthorize("hasAuthority('calendario_reservar_amenidades:read')")
        @Operation(summary = "Listar calendario de reservas de una amenidad", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<ReservaAmenidadResponseDTO>>> listarReservasAmenidad(
                        @PathVariable UUID amenidadId,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(Sort.Direction.DESC, FIELD_FECHA_EVENTO));

                Page<ReservaAmenidadResponseDTO> response = amenidadService.listarReservasPorAmenidad(amenidadId,
                                tenantId, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                CondominioErrorCode.SUCCESS_AMENIDAD.getDefaultMessage()));
        }

        @GetMapping("/reservas/casa/{casaId}")
        @PreAuthorize("hasAuthority('casa_reservaciones:read')")
        @Operation(summary = "Listar reservas asociadas a una casa", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<ReservaAmenidadResponseDTO>>> listarReservasCasa(
                        @PathVariable UUID casaId,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(Sort.Direction.DESC, FIELD_FECHA_EVENTO));

                Page<ReservaAmenidadResponseDTO> response = amenidadService.listarReservasPorCasa(casaId, tenantId,
                                pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AMENIDAD.getCodError(),
                                "Reservaciones de la casa recuperadas exitosamente."));
        }
}
