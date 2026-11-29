package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.modules.condominio.dto.CondonarRecargoRequestDTO;
import com.gotremi.modules.condominio.dto.ReglaMorosidadRequestDTO;
import com.gotremi.modules.condominio.dto.ReglaMorosidadResponseDTO;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.service.MorosidadService;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/condominio/morosidad")
@RequiredArgsConstructor
@Tag(name = "Condominio - Reglas de Morosidad y Recargos", description = "Configuración de porcentajes de recargo, días de gracia, condonación de morosidad y job de recargos")
public class ReglaMorosidadController {

        private final MorosidadService morosidadService;

        @PostMapping("/reglas")
        @PreAuthorize("hasAuthority('admin_morosidad:create')")
        @Operation(summary = "Configurar o registrar regla de morosidad", description = "Define porcentaje de recargo y días de gracia global del tenant o específica para una casa.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<ReglaMorosidadResponseDTO>> guardarRegla(
                        @Valid @RequestBody ReglaMorosidadRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                ReglaMorosidadResponseDTO response = morosidadService.guardarRegla(requestDTO, tenantId, usuarioId);

                return ResponseEntity
                                .status(HttpStatus.CREATED)
                                .body(ApiResponse.created(
                                                response,
                                                CondominioErrorCode.SUCCESS_MOROSIDAD.getCodError(),
                                                "Regla de morosidad guardada exitosamente."));
        }

        @GetMapping("/reglas")
        @PreAuthorize("hasAuthority('admin_morosidad:read')")
        @Operation(summary = "Consultar regla aplicable", description = "Obtiene la regla de morosidad aplicable a una casa o la regla global del condominio.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<ReglaMorosidadResponseDTO>> obtenerRegla(
                        @RequestParam(value = "casaId", required = false) UUID casaId,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                ReglaMorosidadResponseDTO response = morosidadService.obtenerRegla(casaId, tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_MOROSIDAD.getCodError(),
                                "Regla de morosidad obtenida exitosamente."));
        }

        @GetMapping("/reglas/{id}")
        @PreAuthorize("hasAuthority('admin_morosidad:read')")
        @Operation(summary = "Consultar regla por ID", description = "Obtiene el detalle específico de una regla de morosidad mediante su UUID.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<ReglaMorosidadResponseDTO>> obtenerReglaPorId(
                        @PathVariable("id") UUID id,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                ReglaMorosidadResponseDTO response = morosidadService.obtenerReglaPorId(id, tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_MOROSIDAD.getCodError(),
                                "Regla de morosidad obtenida exitosamente."));
        }

        @PutMapping("/reglas/{id}")
        @PreAuthorize("hasAuthority('admin_morosidad:update')")
        @Operation(summary = "Actualizar regla de morosidad", description = "Modifica los porcentajes, días de gracia o políticas de una regla existente.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<ReglaMorosidadResponseDTO>> actualizarRegla(
                        @PathVariable("id") UUID id,
                        @Valid @RequestBody ReglaMorosidadRequestDTO requestDTO,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                ReglaMorosidadResponseDTO response = morosidadService.actualizarRegla(id, requestDTO, tenantId,
                                usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_MOROSIDAD.getCodError(),
                                "Regla de morosidad actualizada exitosamente."));
        }

        @DeleteMapping("/reglas/{id}")
        @PreAuthorize("hasAuthority('admin_morosidad:delete')")
        @Operation(summary = "Eliminar regla personalizada de morosidad", description = "Elimina la regla particular asignada a una casa, haciendo que vuelva a regirse por la regla global del condominio.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Void>> eliminarRegla(
                        @PathVariable("id") UUID id,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                morosidadService.eliminarRegla(id, tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                null,
                                CondominioErrorCode.SUCCESS_MOROSIDAD.getCodError(),
                                "Regla personalizada de morosidad eliminada exitosamente. La casa vuelve a utilizar la regla global."));
        }

        @GetMapping("/reglas/todas")
        @PreAuthorize("hasAuthority('admin_morosidad:read')")
        @Operation(summary = "Listar todas las reglas de morosidad configuradas", description = "Lista paginada de todas las reglas particulares y globales.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<ReglaMorosidadResponseDTO>>> listarReglas(
                        @RequestParam(value = "page", defaultValue = "0") int page,
                        @RequestParam(value = "size", defaultValue = "20") int size,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)));

                Page<ReglaMorosidadResponseDTO> response = morosidadService.listarReglas(tenantId, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_MOROSIDAD.getCodError(),
                                "Listado de reglas obtenido exitosamente."));
        }

        @PostMapping("/aplicar-recargos")
        @PreAuthorize("hasAuthority('admin_morosidad_recargos:create')")
        @Operation(summary = "Ejecutar cálculo de recargos por morosidad", description = "Aplica los recargos automáticos a los cargos vencidos que hayan superado los días de gracia.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Map<String, Object>>> aplicarRecargos(
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                int recargos = morosidadService.aplicarRecargosMorosidad(tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                Map.of("recargosAplicados", recargos),
                                CondominioErrorCode.SUCCESS_MOROSIDAD.getCodError(),
                                String.format("Proceso de morosidad completado: %d recargos aplicados.", recargos)));
        }

        @PostMapping("/cargos/{cargoId}/condonar-recargo")
        @PreAuthorize("hasAuthority('admin_morosidad_recargos:delete')")
        @Operation(summary = "Condonar recargo por morosidad de un cargo", description = "Elimina y perdona el monto de recargo aplicado a un cargo específico, recalculando el saldo pendiente.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Void>> condonarRecargo(
                        @PathVariable("cargoId") UUID cargoId,
                        @Valid @RequestBody CondonarRecargoRequestDTO requestDTO,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                morosidadService.condonarRecargo(cargoId, requestDTO.motivo(), tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                null,
                                CondominioErrorCode.SUCCESS_MOROSIDAD.getCodError(),
                                "Recargo por morosidad condonado exitosamente."));
        }
}
