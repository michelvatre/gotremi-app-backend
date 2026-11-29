package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.core.response.ErrorNotificationResponse;
import com.gotremi.modules.condominio.dto.CasaFilterRequest;
import com.gotremi.modules.condominio.dto.CasaRequestDTO;
import com.gotremi.modules.condominio.dto.CasaResponseDTO;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.service.CasaService;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/condominio/admin/casas")
@RequiredArgsConstructor
@Tag(name = "Condominio - Administración de Casas", description = "Gestión de catálogo, catastro e inventario de unidades residenciales por condominio")
public class CasaAdminController {

        public static final String FIELD_NUMERO_IDENTIFICADOR = "numeroIdentificador";

        private final CasaService casaService;

        @PostMapping
        @PreAuthorize("hasAuthority('admin_casa:create')")
        @Operation(summary = "Registrar nueva casa", description = "Crea una nueva unidad residencial en el condominio actual.", security = @SecurityRequirement(name = "BearerAuth"))
        @ApiResponses({
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Casa creada exitosamente"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos de entrada inválidos", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class))),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Identificador de casa duplicado", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
        })
        public ResponseEntity<ApiResponse<CasaResponseDTO>> crearCasa(
                        @Valid @RequestBody CasaRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID (opcional, si no se envía se toma del JWT)") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                CasaResponseDTO response = casaService.crearCasa(requestDTO, tenantId, usuarioId);

                return ResponseEntity
                                .status(HttpStatus.CREATED)
                                .body(ApiResponse.created(
                                                response,
                                                CondominioErrorCode.SUCCESS_CASA.getCodError(),
                                                "Casa registrada exitosamente."));
        }

        @PutMapping("/{id}")
        @PreAuthorize("hasAuthority('admin_casa:update')")
        @Operation(summary = "Actualizar casa", description = "Modifica los datos de una unidad residencial existente.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<CasaResponseDTO>> actualizarCasa(
                        @PathVariable("id") UUID id,
                        @Valid @RequestBody CasaRequestDTO requestDTO,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                CasaResponseDTO response = casaService.actualizarCasa(id, requestDTO, tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_CASA.getCodError(),
                                "Casa actualizada exitosamente."));
        }

        @GetMapping("/{id}")
        @PreAuthorize("hasAuthority('admin_casa:read')")
        @Operation(summary = "Consultar casa por ID", description = "Obtiene los detalles completos de una casa.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<CasaResponseDTO>> obtenerCasaPorId(
                        @PathVariable("id") UUID id,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                CasaResponseDTO response = casaService.obtenerCasaPorId(id, tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_CASA.getCodError(),
                                "Casa consultada exitosamente."));
        }

        @GetMapping
        @PreAuthorize("hasAuthority('admin_casa:read')")
        @Operation(summary = "Listar casas paginadas", description = "Consulta el listado de casas del condominio con paginación y filtros opcionales.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<CasaResponseDTO>>> listarCasas(
                        @ModelAttribute CasaFilterRequest filter,
                        @PageableDefault(size = 10, sort = FIELD_NUMERO_IDENTIFICADOR, direction = Sort.Direction.ASC) Pageable pageable,
                        @Parameter(description = "Tenant ID (opcional, si no se envía se toma del JWT)") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                Page<CasaResponseDTO> response = casaService.listarCasasPaginado(tenantId, filter, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_CASA.getCodError(),
                                "Listado de casas obtenido exitosamente."));
        }

        @PatchMapping("/{id}/estatus")
        @PreAuthorize("hasAuthority('admin_casa:update')")
        @Operation(summary = "Cambiar estatus de casa", description = "Modifica el estado operativo (ACTIVA, INACTIVA, SUSPENDIDA) de una casa.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Void>> cambiarEstatus(
                        @PathVariable("id") UUID id,
                        @RequestParam("nuevoEstatus") EstatusCasa nuevoEstatus,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                casaService.cambiarEstatusCasa(id, nuevoEstatus, tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                null,
                                CondominioErrorCode.SUCCESS_CASA.getCodError(),
                                "Estatus de la casa modificado exitosamente."));
        }
}
