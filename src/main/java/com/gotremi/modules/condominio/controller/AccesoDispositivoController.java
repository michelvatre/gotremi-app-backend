package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.modules.condominio.dto.AccesoDispositivoDTO;
import com.gotremi.modules.condominio.dto.AprobacionSolicitudDispositivoDTO;
import com.gotremi.modules.condominio.dto.SolicitudDispositivoRequestDTO;
import com.gotremi.modules.condominio.dto.SolicitudDispositivoResponseDTO;
import com.gotremi.modules.condominio.enums.EstatusDispositivo;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.service.AccesoDispositivoService;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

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

        @GetMapping("/dispositivos/{id}")
        @PreAuthorize("hasAuthority('dispositivos:read')")
        @Operation(summary = "Consultar tag RFID o control por ID", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<AccesoDispositivoDTO>> obtenerDispositivoPorId(
                        @PathVariable UUID id,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                AccesoDispositivoDTO response = accesoService.obtenerDispositivoPorId(id, tenantId);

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

                SolicitudDispositivoResponseDTO response = accesoService.solicitarDispositivo(requestDTO, tenantId,
                                usuarioId);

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
        @Operation(summary = "Listar tags RFID asignados a una casa", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<AccesoDispositivoDTO>>> listarDispositivosCasa(
                        @PathVariable UUID casaId,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(Sort.Direction.DESC, FIELD_CREATED_AT));

                Page<AccesoDispositivoDTO> response = accesoService.listarDispositivosPorCasa(casaId, tenantId,
                                pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getDefaultMessage()));
        }

        @GetMapping("/solicitudes")
        @PreAuthorize("hasAuthority('dispositivos_general_solicitud:read')")
        @Operation(summary = "Listar todas las solicitudes de tags RFID del condominio", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<SolicitudDispositivoResponseDTO>>> listarSolicitudes(
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(Sort.Direction.DESC, FIELD_CREATED_AT));

                Page<SolicitudDispositivoResponseDTO> response = accesoService.listarSolicitudes(tenantId, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getDefaultMessage()));
        }

        @GetMapping("/solicitudes/mis-solicitudes")
        @PreAuthorize("hasAuthority('dispositivos_solicitud:read')")
        @Operation(summary = "Listar solicitudes de tags realizadas por el usuario autenticado", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<SolicitudDispositivoResponseDTO>>> listarMisSolicitudes(
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(Sort.Direction.DESC, FIELD_CREATED_AT));

                Page<SolicitudDispositivoResponseDTO> response = accesoService.listarMisSolicitudes(tenantId, usuarioId,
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
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(Sort.Direction.DESC, FIELD_CREATED_AT));

                Page<SolicitudDispositivoResponseDTO> response = accesoService.listarSolicitudesPorCasa(casaId,
                                tenantId,
                                pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DISPOSITIVO.getCodError(),
                                "Solicitudes de la casa recuperadas exitosamente."));
        }
}
