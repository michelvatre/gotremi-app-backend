package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.modules.condominio.dto.CatalogoConceptoRequestDTO;
import com.gotremi.modules.condominio.dto.CatalogoConceptoResponseDTO;
import com.gotremi.modules.condominio.dto.ConceptoDisponibleResidenteDTO;
import com.gotremi.modules.condominio.enums.FrecuenciaConcepto;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.service.CatalogoConceptoService;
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
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/condominio/catalogo-conceptos")
@RequiredArgsConstructor
@Tag(name = "Condominio - Catálogo de Conceptos y Cuotas", description = "Gestión parametrizable de cuotas, servicios y conceptos de cobro por condominio")
public class CatalogoConceptoController {

        private final CatalogoConceptoService conceptoService;

        @GetMapping
        @PreAuthorize("hasAuthority('admin_catalogo_concepto:read')")
        @Operation(summary = "Listar conceptos del catálogo con filtros y paginación", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<CatalogoConceptoResponseDTO>>> listarConceptos(
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        @RequestParam(required = false) Boolean activo,
                        @RequestParam(required = false) TipoCargo tipoCargo,
                        @RequestParam(required = false) FrecuenciaConcepto frecuencia,
                        @RequestParam(required = false) Boolean permiteSolicitudResidente,
                        @RequestParam(required = false) String search,
                        @RequestParam(defaultValue = "0") int page,
                        @RequestParam(defaultValue = "20") int size,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                log.debug("GET /api/v1/condominio/catalogo-conceptos - tenantId={}", tenantId);
                Pageable pageable = PageRequest.of(page, size);
                Page<CatalogoConceptoResponseDTO> resultado = conceptoService.listarConceptos(
                                tenantId, activo, tipoCargo, frecuencia, permiteSolicitudResidente, search, pageable);
                return ResponseEntity.ok(ApiResponse.success(
                                resultado,
                                CondominioErrorCode.SUCCESS_CONCEPTO.getCodError(),
                                "Conceptos del catálogo obtenidos exitosamente."));
        }

        @GetMapping("/{id}")
        @PreAuthorize("hasAuthority('admin_catalogo_concepto:read')")
        @Operation(summary = "Obtener concepto por ID", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<CatalogoConceptoResponseDTO>> obtenerConceptoPorId(
                        @PathVariable UUID id,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                log.debug("GET /api/v1/condominio/catalogo-conceptos/{} - tenantId={}", id, tenantId);
                CatalogoConceptoResponseDTO dto = conceptoService.obtenerConceptoPorId(id, tenantId);
                return ResponseEntity.ok(ApiResponse.success(
                                dto,
                                CondominioErrorCode.SUCCESS_CONCEPTO.getCodError(),
                                "Concepto obtenido exitosamente."));
        }

        @GetMapping("/clave/{clave}")
        @PreAuthorize("hasAuthority('admin_catalogo_concepto:read')")
        @Operation(summary = "Obtener concepto por clave única", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<CatalogoConceptoResponseDTO>> obtenerConceptoPorClave(
                        @PathVariable String clave,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                log.debug("GET /api/v1/condominio/catalogo-conceptos/clave/{} - tenantId={}", clave, tenantId);
                CatalogoConceptoResponseDTO dto = conceptoService.obtenerConceptoPorClave(clave, tenantId);
                return ResponseEntity.ok(ApiResponse.success(
                                dto,
                                CondominioErrorCode.SUCCESS_CONCEPTO.getCodError(),
                                "Concepto obtenido exitosamente."));
        }

        @GetMapping("/disponibles-residente")
        @PreAuthorize("hasAuthority('residente_catalogo_concepto:read')")
        @Operation(summary = "Listar conceptos y servicios disponibles para solicitud por residentes (paginado)", description = "Obtiene los conceptos activos disponibles para solicitud por residentes con soporte para filtros y scroll infinito.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<ConceptoDisponibleResidenteDTO>>> listarDisponiblesResidente(
                        @Parameter(description = "Texto de búsqueda general (filtra por nombre, clave o descripción)") @RequestParam(value = "query", required = false) String query,
                        @Parameter(description = "Texto alternativo de búsqueda (alias de query)") @RequestParam(value = "search", required = false) String search,
                        @Parameter(description = "Filtro opcional por tipo de cargo o categoría del concepto") @RequestParam(value = "tipoCargo", required = false) TipoCargo tipoCargo,
                        @PageableDefault(page = 0, size = 15) Pageable pageable,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                String filtroTexto = (query != null && !query.isBlank()) ? query.trim()
                                : (search != null && !search.isBlank() ? search.trim() : null);

                log.debug("GET /api/v1/condominio/catalogo-conceptos/disponibles-residente - tenantId={}, filtro={}, tipoCargo={}, page={}, size={}",
                                tenantId, filtroTexto, tipoCargo, pageable.getPageNumber(), pageable.getPageSize());

                Page<ConceptoDisponibleResidenteDTO> pagina = conceptoService
                                .listarConceptosDisponiblesResidente(tenantId, tipoCargo, filtroTexto, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                pagina,
                                CondominioErrorCode.SUCCESS_CONCEPTO.getCodError(),
                                "Servicios y conceptos disponibles para residentes obtenidos exitosamente."));
        }

        @PostMapping
        @PreAuthorize("hasAuthority('admin_catalogo_concepto:create')")
        @Operation(summary = "Registrar nuevo concepto o cuota en el catálogo", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<CatalogoConceptoResponseDTO>> crearConcepto(
                        @Valid @RequestBody CatalogoConceptoRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                log.debug("POST /api/v1/condominio/catalogo-conceptos - tenantId={}, clave={}", tenantId,
                                requestDTO.clave());
                CatalogoConceptoResponseDTO creado = conceptoService.crearConcepto(requestDTO, tenantId, usuarioId);
                return ResponseEntity.status(HttpStatus.CREATED)
                                .body(ApiResponse.created(
                                                creado,
                                                CondominioErrorCode.SUCCESS_CONCEPTO.getCodError(),
                                                "Concepto creado exitosamente en el catálogo."));
        }

        @PutMapping("/{id}")
        @PreAuthorize("hasAuthority('admin_catalogo_concepto:update')")
        @Operation(summary = "Actualizar concepto del catálogo", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<CatalogoConceptoResponseDTO>> actualizarConcepto(
                        @PathVariable UUID id,
                        @Valid @RequestBody CatalogoConceptoRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                log.debug("PUT /api/v1/condominio/catalogo-conceptos/{} - tenantId={}", id, tenantId);
                CatalogoConceptoResponseDTO actualizado = conceptoService.actualizarConcepto(id, requestDTO, tenantId,
                                usuarioId);
                return ResponseEntity.ok(ApiResponse.success(
                                actualizado,
                                CondominioErrorCode.SUCCESS_CONCEPTO.getCodError(),
                                "Concepto actualizado exitosamente."));
        }

        @PatchMapping("/{id}/estatus")
        @PreAuthorize("hasAuthority('admin_catalogo_concepto:update')")
        @Operation(summary = "Activar o desactivar concepto del catálogo", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<CatalogoConceptoResponseDTO>> cambiarEstatusActivo(
                        @PathVariable UUID id,
                        @RequestParam boolean activo,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                log.debug("PATCH /api/v1/condominio/catalogo-conceptos/{}/estatus - tenantId={}, activo={}", id,
                                tenantId, activo);
                CatalogoConceptoResponseDTO actualizado = conceptoService.cambiarEstatusActivo(id, activo, tenantId,
                                usuarioId);
                return ResponseEntity.ok(ApiResponse.success(
                                actualizado,
                                CondominioErrorCode.SUCCESS_CONCEPTO.getCodError(),
                                "Estatus del concepto actualizado exitosamente."));
        }

        @DeleteMapping("/{id}")
        @PreAuthorize("hasAuthority('admin_catalogo_concepto:delete')")
        @Operation(summary = "Eliminar concepto del catálogo", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Void>> eliminarConcepto(
                        @PathVariable UUID id,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                log.debug("DELETE /api/v1/condominio/catalogo-conceptos/{} - tenantId={}", id, tenantId);
                conceptoService.eliminarConcepto(id, tenantId, usuarioId);
                return ResponseEntity.ok(ApiResponse.success(
                                null,
                                CondominioErrorCode.SUCCESS_CONCEPTO.getCodError(),
                                "Concepto eliminado exitosamente del catálogo."));
        }
}
