package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.core.response.ErrorNotificationResponse;
import com.gotremi.modules.condominio.dto.MultaActualizacionRequestDTO;
import com.gotremi.modules.condominio.dto.MultaCancelacionRequestDTO;
import com.gotremi.modules.condominio.dto.MultaFiltroDTO;
import com.gotremi.modules.condominio.dto.MultaRequestDTO;
import com.gotremi.modules.condominio.dto.MultaResponseDTO;
import com.gotremi.modules.condominio.enums.EstatusMulta;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.service.MultaService;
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

import java.util.Set;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/condominio/multas")
@RequiredArgsConstructor
@Tag(name = "Multas y Sanciones", description = "Emisión, actualización, condonación y control de penalizaciones por infracciones a los reglamentos del condominio")
public class MultaController {

    public static final String FIELD_CREATED_AT = "createdAt";
    public static final String FIELD_FECHA_INCIDENCIA = "fechaIncidencia";
    public static final String FIELD_MONTO = "monto";
    public static final String FIELD_ESTATUS = "estatus";

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            FIELD_CREATED_AT,
            FIELD_FECHA_INCIDENCIA,
            FIELD_MONTO,
            FIELD_ESTATUS
    );

    private final MultaService multaService;

    @PostMapping
    @PreAuthorize("hasAuthority('multa:create')")
    @Operation(summary = "Emitir multa a una casa con evidencia y cargo automático", security = @SecurityRequirement(name = "BearerAuth"))
    @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Multa emitida"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos de multa inválidos", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
    })
    public ResponseEntity<ApiResponse<MultaResponseDTO>> emitirMulta(
            @Valid @RequestBody MultaRequestDTO requestDTO,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request
    ) {
        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

        MultaResponseDTO response = multaService.emitirMulta(requestDTO, tenantId, usuarioId);

        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                response,
                CondominioErrorCode.SUCCESS_MULTA.getCodError(),
                "Multa emitida y facturada exitosamente."
        ));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('multa:update')")
    @Operation(summary = "Modificar multa existente", description = "Actualiza montos, motivos o evidencias de una multa no pagada y sincroniza su cuenta por cobrar.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<MultaResponseDTO>> actualizarMulta(
            @PathVariable UUID id,
            @Valid @RequestBody MultaActualizacionRequestDTO requestDTO,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request
    ) {
        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

        MultaResponseDTO response = multaService.actualizarMulta(id, requestDTO, tenantId, usuarioId);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                CondominioErrorCode.SUCCESS_MULTA.getCodError(),
                "Multa y cargo asociado actualizados exitosamente."
        ));
    }

    @PutMapping("/{id}/cancelar")
    @PreAuthorize("hasAuthority('multa:cancel')")
    @Operation(summary = "Cancelar o condonar multa", description = "Cancela la infracción, anula la cuenta por cobrar asociada y ajusta el adeudo de la casa.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<MultaResponseDTO>> cancelarMulta(
            @PathVariable UUID id,
            @Valid @RequestBody MultaCancelacionRequestDTO requestDTO,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request
    ) {
        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

        MultaResponseDTO response = multaService.cancelarMulta(id, requestDTO, tenantId, usuarioId);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                CondominioErrorCode.SUCCESS_MULTA.getCodError(),
                "Multa cancelada y cargo anulado exitosamente."
        ));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('multa:delete')")
    @Operation(summary = "Eliminar registro de multa", description = "Elimina físicamente el registro de multa y su cargo no pagado.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<Void>> eliminarMulta(
            @PathVariable UUID id,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request
    ) {
        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

        multaService.eliminarMulta(id, tenantId, usuarioId);

        return ResponseEntity.ok(ApiResponse.success(
                null,
                CondominioErrorCode.SUCCESS_MULTA.getCodError(),
                "Multa eliminada exitosamente."
        ));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('multa:read') or hasAuthority('my_multa:read')")
    @Operation(summary = "Consultar detalle de una multa por ID", description = "Valida propiedad de la casa para residentes (anti-BOLA) cuando no tienen permiso administrativo multa:read.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<MultaResponseDTO>> obtenerMultaPorId(
            @PathVariable UUID id,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request
    ) {
        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
        boolean esAdmin = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "multa:read".equals(a.getAuthority()));

        MultaResponseDTO response = multaService.obtenerMultaPorId(id, tenantId, usuarioId, esAdmin);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                CondominioErrorCode.SUCCESS_MULTA.getCodError(),
                CondominioErrorCode.SUCCESS_MULTA.getDefaultMessage()
        ));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('multa:read')")
    @Operation(summary = "Listar todas las multas del condominio con filtros avanzados", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<Page<MultaResponseDTO>>> listarMultas(
            @RequestParam(name = "casaId", required = false) UUID casaId,
            @RequestParam(name = "estatus", required = false) EstatusMulta estatus,
            @RequestParam(name = "categoriaMulta", required = false) String categoriaMulta,
            @RequestParam(name = "search", required = false) String search,
            @RequestParam(name = "fechaInicio", required = false) String fechaInicio,
            @RequestParam(name = "fechaFin", required = false) String fechaFin,
            @RequestParam(name = "campoFecha", defaultValue = FIELD_FECHA_INCIDENCIA) String campoFecha,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            @RequestParam(name = "sortBy", defaultValue = FIELD_CREATED_AT) String sortBy,
            @RequestParam(name = "direction", defaultValue = "DESC") String direction,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request
    ) {
        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        Pageable pageable = resolverPageable(page, size, sortBy, direction, FIELD_CREATED_AT);
        MultaFiltroDTO filtro = new MultaFiltroDTO(casaId, estatus, categoriaMulta, search, fechaInicio, fechaFin, campoFecha);

        Page<MultaResponseDTO> response = multaService.listarMultas(filtro, tenantId, pageable);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                CondominioErrorCode.SUCCESS_MULTA.getCodError(),
                CondominioErrorCode.SUCCESS_MULTA.getDefaultMessage()
        ));
    }

    @GetMapping("/casa/{casaId}")
    @PreAuthorize("hasAuthority('multa:read')")
    @Operation(summary = "Listar multas emitidas a una casa específica (Admin)", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<Page<MultaResponseDTO>>> listarMultasCasa(
            @PathVariable UUID casaId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request
    ) {
        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        Pageable pageable = resolverPageable(page, size, FIELD_CREATED_AT, "DESC", FIELD_CREATED_AT);

        Page<MultaResponseDTO> response = multaService.listarMultasPorCasa(casaId, tenantId, pageable);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                CondominioErrorCode.SUCCESS_MULTA.getCodError(),
                CondominioErrorCode.SUCCESS_MULTA.getDefaultMessage()
        ));
    }

    @GetMapping("/mis-multas")
    @PreAuthorize("hasAuthority('my_multa:read')")
    @Operation(summary = "Consultar multas de las viviendas aprobadas del residente autenticado con filtros avanzados (Anti-IDOR)", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<Page<MultaResponseDTO>>> listarMisMultas(
            @RequestParam(name = "casaId", required = false) UUID casaId,
            @RequestParam(name = "estatus", required = false) EstatusMulta estatus,
            @RequestParam(name = "categoriaMulta", required = false) String categoriaMulta,
            @RequestParam(name = "search", required = false) String search,
            @RequestParam(name = "fechaInicio", required = false) String fechaInicio,
            @RequestParam(name = "fechaFin", required = false) String fechaFin,
            @RequestParam(name = "campoFecha", defaultValue = FIELD_FECHA_INCIDENCIA) String campoFecha,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            @RequestParam(name = "sortBy", defaultValue = FIELD_CREATED_AT) String sortBy,
            @RequestParam(name = "direction", defaultValue = "DESC") String direction,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request
    ) {
        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
        Pageable pageable = resolverPageable(page, size, sortBy, direction, FIELD_CREATED_AT);
        MultaFiltroDTO filtro = new MultaFiltroDTO(casaId, estatus, categoriaMulta, search, fechaInicio, fechaFin, campoFecha);

        Page<MultaResponseDTO> response = multaService.listarMisMultas(filtro, tenantId, usuarioId, pageable);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                CondominioErrorCode.SUCCESS_MULTA.getCodError(),
                "Multas del residente recuperadas exitosamente."
        ));
    }

    private Pageable resolverPageable(int page, int size, String sortBy, String direction, String defaultField) {
        Sort.Direction dir = "ASC".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        String validSort = (sortBy != null && ALLOWED_SORT_FIELDS.contains(sortBy)) ? sortBy : defaultField;
        return PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by(dir, validSort));
    }
}
