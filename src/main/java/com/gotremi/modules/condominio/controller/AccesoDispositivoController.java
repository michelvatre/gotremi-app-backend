package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.modules.condominio.dto.AccesoDispositivoDTO;
import com.gotremi.modules.condominio.dto.AprobacionSolicitudDispositivoDTO;
import com.gotremi.modules.condominio.dto.DisponibilidadDispositivoDTO;
import com.gotremi.modules.condominio.dto.EntregaSolicitudDispositivoRequestDTO;
import com.gotremi.modules.condominio.dto.InventarioDispositivoConfigRequestDTO;
import com.gotremi.modules.condominio.dto.InventarioDispositivoResponseDTO;
import com.gotremi.modules.condominio.dto.InventarioMovimientoRequestDTO;
import com.gotremi.modules.condominio.dto.InventarioMovimientoResponseDTO;
import com.gotremi.modules.condominio.dto.SolicitudDispositivoRequestDTO;
import com.gotremi.modules.condominio.dto.SolicitudDispositivoResponseDTO;
import com.gotremi.modules.condominio.enums.EstatusDispositivo;
import com.gotremi.modules.condominio.enums.EstatusSolicitudDispositivo;
import com.gotremi.modules.condominio.enums.TipoDispositivoAcceso;
import com.gotremi.modules.condominio.enums.TipoMovimientoInventarioDispositivo;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.service.AccesoDispositivoService;
import com.gotremi.modules.condominio.service.InventarioDispositivoService;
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
@RequestMapping("/api/v1/condominio/accesos")
@RequiredArgsConstructor
@Tag(name = "Accesos y Tags RFID", description = "Control de dispositivos físicos de acceso (Tags peatonales, vehiculares, NFC) y solicitudes de compra")
public class AccesoDispositivoController {

        public static final String FIELD_CREATED_AT = "createdAt";
        public static final String FIELD_FECHA_EMISION = "fechaEmision";

        private final AccesoDispositivoService accesoService;
        private final InventarioDispositivoService inventarioService;

        @PostMapping("/dispositivos")
        @PreAuthorize("hasAuthority('dispositivos:create')")
        @Operation(summary = "Asignar tag RFID o control a una casa", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<AccesoDispositivoDTO>> asignarDispositivo(
                        @Valid @RequestBody AccesoDispositivoDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                AccesoDispositivoDTO response = accesoService.asignarDispositivo(requestDTO, tenantId, usuarioId);

                return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                                response,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                "Dispositivo de acceso asignado exitosamente."));
        }

        @PutMapping("/dispositivos/{id}")
        @PreAuthorize("hasAuthority('dispositivos:update')")
        @Operation(summary = "Actualizar datos de tag RFID o control asignado", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<AccesoDispositivoDTO>> actualizarDispositivo(
                        @PathVariable UUID id,
                        @Valid @RequestBody AccesoDispositivoDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                AccesoDispositivoDTO response = accesoService.actualizarDispositivo(id, requestDTO, tenantId,
                                usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                "Dispositivo de acceso actualizado exitosamente."));
        }

        @PatchMapping("/dispositivos/{id}/estatus")
        @PreAuthorize("hasAuthority('dispositivos:update')")
        @Operation(summary = "Actualizar estatus de tag RFID (Suspender por adeudo, Pérdida o Activar)", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<AccesoDispositivoDTO>> actualizarEstatus(
                        @PathVariable UUID id,
                        @RequestParam EstatusDispositivo estatus,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                AccesoDispositivoDTO response = accesoService.actualizarEstatusDispositivo(id, estatus, tenantId,
                                usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                "Estatus de dispositivo actualizado exitosamente."));
        }

        @GetMapping("/dispositivos")
        @PreAuthorize("hasAuthority('dispositivos:create') or hasAuthority('dispositivos:update') or hasAuthority('dispositivos_general_solicitud:read')")
        @Operation(summary = "Listar inventario global de dispositivos del condominio con filtros", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<AccesoDispositivoDTO>>> listarDispositivosGlobal(
                        @RequestParam(name = "search", required = false) String search,
                        @RequestParam(name = "casaId", required = false) UUID casaId,
                        @RequestParam(name = "tipoDispositivo", required = false) TipoDispositivoAcceso tipoDispositivo,
                        @RequestParam(name = "estatus", required = false) EstatusDispositivo estatus,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @RequestParam(name = "sortBy", defaultValue = FIELD_CREATED_AT) String sortBy,
                        @RequestParam(name = "direction", defaultValue = "DESC") String direction,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                Sort.Direction dir = "ASC".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
                String validSort = resolverCampoOrdenamientoDispositivos(sortBy);
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(dir, validSort));

                Page<AccesoDispositivoDTO> response = accesoService.listarDispositivosGlobal(
                                search, casaId, tipoDispositivo, estatus, tenantId, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getDefaultMessage()));
        }

        @GetMapping("/dispositivos/{id}")
        @PreAuthorize("hasAuthority('dispositivos:read')")
        @Operation(summary = "Consultar tag RFID o control por ID", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<AccesoDispositivoDTO>> obtenerDispositivoPorId(
                        @PathVariable UUID id,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = esAdministradorAccesos(authentication);

                AccesoDispositivoDTO response = accesoService.obtenerDispositivoPorId(id, tenantId, usuarioId, esAdmin);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                "Dispositivo consultado exitosamente."));
        }

        @DeleteMapping("/dispositivos/{id}")
        @PreAuthorize("hasAuthority('dispositivos:delete')")
        @Operation(summary = "Dar de baja o desvincular tag RFID", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Void>> eliminarDispositivo(
                        @PathVariable UUID id,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                accesoService.eliminarDispositivo(id, tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                null,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                "Dispositivo eliminado exitosamente."));
        }

        @PostMapping("/solicitudes")
        @PreAuthorize("hasAuthority('dispositivos_solicitud:create')")
        @Operation(summary = "Solicitar compra de nuevo tag RFID o control", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<SolicitudDispositivoResponseDTO>> solicitarDispositivo(
                        @Valid @RequestBody SolicitudDispositivoRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = esAdministradorAccesos(authentication);

                SolicitudDispositivoResponseDTO response = accesoService.solicitarDispositivo(requestDTO, tenantId,
                                usuarioId, esAdmin);

                return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                                response,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                "Solicitud de dispositivo registrada exitosamente."));
        }

        @PutMapping("/solicitudes/{id}/resolver")
        @PreAuthorize("hasAuthority('dispositivos_solicitud:update')")
        @Operation(summary = "Aprobar o rechazar solicitud de tag RFID con generación de cargo automático", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<SolicitudDispositivoResponseDTO>> resolverSolicitud(
                        @PathVariable UUID id,
                        @Valid @RequestBody AprobacionSolicitudDispositivoDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                SolicitudDispositivoResponseDTO response = accesoService.resolverSolicitudDispositivo(id, requestDTO,
                                tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                "Solicitud de dispositivo resuelta exitosamente."));
        }

        @PutMapping("/solicitudes/{id}/entregar")
        @PreAuthorize("hasAuthority('dispositivos_solicitud:update') or hasAuthority('dispositivos:create')")
        @Operation(summary = "Registrar entrega física de solicitud pagada y opcionalmente asignar los números de serie a la vivienda", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<SolicitudDispositivoResponseDTO>> entregarSolicitud(
                        @PathVariable UUID id,
                        @Valid @RequestBody(required = false) EntregaSolicitudDispositivoRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                SolicitudDispositivoResponseDTO response = accesoService.entregarSolicitudDispositivo(
                                id, requestDTO, tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                "Entrega física de dispositivo registrada exitosamente."));
        }

        @DeleteMapping("/solicitudes/{id}")
        @PreAuthorize("hasAuthority('dispositivos_solicitud:delete') or hasAuthority('dispositivos_solicitud:create')")
        @Operation(summary = "Cancelar solicitud de compra de tag RFID", description = "Permite al residente desistir de su solicitud pendiente o al administrador cancelarla", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<SolicitudDispositivoResponseDTO>> cancelarSolicitud(
                        @PathVariable UUID id,
                        @RequestParam(name = "motivo", required = false) String motivo,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean puedeGestionarTodo = authentication != null && authentication.getAuthorities().stream()
                                .anyMatch(a -> a.getAuthority().equalsIgnoreCase("dispositivos_solicitud:update")
                                                || a.getAuthority().equalsIgnoreCase("dispositivos_solicitud:delete"));

                SolicitudDispositivoResponseDTO response = accesoService.cancelarSolicitudDispositivo(
                                id, motivo, tenantId, usuarioId, puedeGestionarTodo);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                "Solicitud de dispositivo cancelada exitosamente."));
        }

        @GetMapping("/dispositivos/casa/{casaId}")
        @PreAuthorize("hasAuthority('dispositivos:read')")
        @Operation(summary = "Listar tags RFID asignados a una casa con filtros opcionales", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<AccesoDispositivoDTO>>> listarDispositivosCasa(
                        @PathVariable UUID casaId,
                        @RequestParam(name = "tipoDispositivo", required = false) TipoDispositivoAcceso tipoDispositivo,
                        @RequestParam(name = "estatus", required = false) EstatusDispositivo estatus,
                        @RequestParam(name = "search", required = false) String search,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @RequestParam(name = "sortBy", defaultValue = FIELD_CREATED_AT) String sortBy,
                        @RequestParam(name = "direction", defaultValue = "DESC") String direction,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = esAdministradorAccesos(authentication);
                Sort.Direction dir = "ASC".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
                String validSort = resolverCampoOrdenamientoDispositivos(sortBy);
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(dir, validSort));

                Page<AccesoDispositivoDTO> response = accesoService.listarDispositivosPorCasa(
                                casaId, tipoDispositivo, estatus, search, tenantId, usuarioId, esAdmin, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getDefaultMessage()));
        }

        @GetMapping("/solicitudes")
        @PreAuthorize("hasAuthority('dispositivos_general_solicitud:read')")
        @Operation(summary = "Listar todas las solicitudes de tags RFID del condominio con filtros", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<SolicitudDispositivoResponseDTO>>> listarSolicitudes(
                        @RequestParam(name = "search", required = false) String search,
                        @RequestParam(name = "casaId", required = false) UUID casaId,
                        @RequestParam(name = "estatus", required = false) EstatusSolicitudDispositivo estatus,
                        @RequestParam(name = "tipoDispositivo", required = false) TipoDispositivoAcceso tipoDispositivo,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @RequestParam(name = "sortBy", defaultValue = FIELD_CREATED_AT) String sortBy,
                        @RequestParam(name = "direction", defaultValue = "DESC") String direction,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                Sort.Direction dir = "ASC".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
                String validSort = resolverCampoOrdenamientoSolicitudes(sortBy);
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(dir, validSort));

                Page<SolicitudDispositivoResponseDTO> response = accesoService.listarSolicitudes(
                                search, casaId, estatus, tipoDispositivo, tenantId, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getDefaultMessage()));
        }

        @GetMapping("/solicitudes/mis-solicitudes")
        @PreAuthorize("hasAuthority('dispositivos_solicitud:read')")
        @Operation(summary = "Listar solicitudes de tags realizadas por el usuario autenticado con filtros avanzados", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<SolicitudDispositivoResponseDTO>>> listarMisSolicitudes(
                        @RequestParam(name = "casaId", required = false) UUID casaId,
                        @RequestParam(name = "tipoDispositivo", required = false) TipoDispositivoAcceso tipoDispositivo,
                        @RequestParam(name = "estatus", required = false) EstatusSolicitudDispositivo estatus,
                        @RequestParam(name = "fechaDesde", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde,
                        @RequestParam(name = "fechaHasta", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaHasta,
                        @RequestParam(name = "search", required = false) String search,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @RequestParam(name = "sortBy", defaultValue = FIELD_CREATED_AT) String sortBy,
                        @RequestParam(name = "direction", defaultValue = "DESC") String direction,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                Sort.Direction dir = "ASC".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
                String validSort = resolverCampoOrdenamientoSolicitudes(sortBy);
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(dir, validSort));

                Page<SolicitudDispositivoResponseDTO> response = accesoService.listarMisSolicitudes(
                                casaId, tipoDispositivo, estatus, fechaDesde, fechaHasta, search, tenantId, usuarioId,
                                pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                "Solicitudes del usuario recuperadas exitosamente."));
        }

        @GetMapping("/solicitudes/casa/{casaId}")
        @PreAuthorize("hasAuthority('dispositivos_solicitud:read')")
        @Operation(summary = "Listar solicitudes de tags correspondientes a una casa", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<SolicitudDispositivoResponseDTO>>> listarSolicitudesPorCasa(
                        @PathVariable UUID casaId,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = esAdministradorAccesos(authentication);
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(Sort.Direction.DESC, FIELD_CREATED_AT));

                Page<SolicitudDispositivoResponseDTO> response = accesoService.listarSolicitudesPorCasa(
                                casaId, tenantId, usuarioId, esAdmin, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                "Solicitudes de la casa recuperadas exitosamente."));
        }

        // =====================================================================
        // INVENTARIO Y STOCK DE DISPOSITIVOS
        // =====================================================================

        @GetMapping("/inventario/disponibilidad")
        @PreAuthorize("hasAuthority('dispositivos_solicitud:read') or hasAuthority('dispositivos:read')")
        @Operation(summary = "Consultar disponibilidad de stock por concepto inventariable para solicitudes", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<List<DisponibilidadDispositivoDTO>>> consultarDisponibilidadInventario(
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                List<DisponibilidadDispositivoDTO> response = inventarioService.consultarDisponibilidad(tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                "Disponibilidad de dispositivos consultada exitosamente."));
        }

        @GetMapping("/inventario")
        @PreAuthorize("hasAuthority('dispositivos:create') or hasAuthority('dispositivos:update') or hasAuthority('dispositivos_general_solicitud:read')")
        @Operation(summary = "Listar inventario dinámico y umbrales de alerta de conceptos inventariables del condominio (Admin)", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<List<InventarioDispositivoResponseDTO>>> listarInventario(
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                List<InventarioDispositivoResponseDTO> response = inventarioService.listarInventario(tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                "Inventario de dispositivos consultado exitosamente."));
        }

        @PutMapping("/inventario/{conceptoId}/config")
        @PreAuthorize("hasAuthority('dispositivos:update') or hasAuthority('dispositivos:create')")
        @Operation(summary = "Configurar umbral mínimo de alerta y control de stock por concepto", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<InventarioDispositivoResponseDTO>> configurarInventario(
                        @PathVariable UUID conceptoId,
                        @Valid @RequestBody InventarioDispositivoConfigRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                InventarioDispositivoResponseDTO response = inventarioService.configurarInventario(
                                conceptoId, requestDTO, tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                "Configuración de inventario guardada exitosamente."));
        }

        @PostMapping("/inventario/{conceptoId}/movimientos")
        @PreAuthorize("hasAuthority('dispositivos:update') or hasAuthority('dispositivos:create')")
        @Operation(summary = "Registrar entrada de compra, ajuste o devolución de stock en inventario por concepto", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<InventarioDispositivoResponseDTO>> registrarMovimientoInventario(
                        @PathVariable UUID conceptoId,
                        @Valid @RequestBody InventarioMovimientoRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                InventarioDispositivoResponseDTO response = inventarioService.registrarMovimientoManual(
                                conceptoId, requestDTO, tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                "Movimiento de inventario registrado exitosamente."));
        }

        @GetMapping("/inventario/movimientos")
        @PreAuthorize("hasAuthority('dispositivos:create') or hasAuthority('dispositivos:update') or hasAuthority('dispositivos_general_solicitud:read')")
        @Operation(summary = "Consultar kardex de movimientos de inventario con filtros", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<InventarioMovimientoResponseDTO>>> listarMovimientosInventario(
                        @RequestParam(name = "conceptoId", required = false) UUID conceptoId,
                        @RequestParam(name = "tipoMovimiento", required = false) TipoMovimientoInventarioDispositivo tipoMovimiento,
                        @RequestParam(name = "fechaDesde", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde,
                        @RequestParam(name = "fechaHasta", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaHasta,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @RequestParam(name = "direction", defaultValue = "DESC") String direction,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                Sort.Direction dir = "ASC".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(dir, FIELD_CREATED_AT));

                Page<InventarioMovimientoResponseDTO> response = inventarioService.listarMovimientos(
                                conceptoId, tipoMovimiento, fechaDesde, fechaHasta, tenantId, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                "Kardex de inventario recuperado exitosamente."));
        }

        private boolean esAdministradorAccesos(Authentication authentication) {
                if (authentication == null) {
                        return false;
                }
                return authentication.getAuthorities().stream()
                                .anyMatch(a -> {
                                        String auth = a.getAuthority();
                                        return "dispositivos:create".equalsIgnoreCase(auth)
                                                        || "dispositivos:update".equalsIgnoreCase(auth)
                                                        || "dispositivos_general_solicitud:read".equalsIgnoreCase(auth)
                                                        || "dispositivos_solicitud:update".equalsIgnoreCase(auth);
                                });
        }

        private String resolverCampoOrdenamientoDispositivos(String sortBy) {
                if (sortBy == null) {
                        return FIELD_CREATED_AT;
                }
                return switch (sortBy) {
                        case FIELD_FECHA_EMISION -> FIELD_FECHA_EMISION;
                        case "numeroSerieCodigo" -> "numeroSerieCodigo";
                        case "estatus" -> "estatus";
                        case "vivienda", "numeroCasa" -> "casa.numeroIdentificador";
                        default -> FIELD_CREATED_AT;
                };
        }

        private String resolverCampoOrdenamientoSolicitudes(String sortBy) {
                if (sortBy == null) {
                        return FIELD_CREATED_AT;
                }
                return switch (sortBy) {
                        case "montoTotal" -> "montoTotal";
                        case "estatus" -> "estatus";
                        case "vivienda", "numeroCasa" -> "casa.numeroIdentificador";
                        default -> FIELD_CREATED_AT;
                };
        }
}
