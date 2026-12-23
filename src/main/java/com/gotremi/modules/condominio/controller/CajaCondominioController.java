package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.core.response.ErrorNotificationResponse;
import com.gotremi.modules.condominio.dto.MovimientoCajaRequestDTO;
import com.gotremi.modules.condominio.dto.MovimientoCajaResponseDTO;
import com.gotremi.modules.condominio.dto.ResumenFinancieroCajaDTO;
import com.gotremi.modules.condominio.dto.TraspasoCajaRequestDTO;
import com.gotremi.modules.condominio.enums.FondoCaja;
import com.gotremi.modules.condominio.enums.TipoMovimientoCaja;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.service.CajaCondominioService;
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
@RequestMapping("/api/v1/condominio/admin/caja")
@RequiredArgsConstructor
@Tag(name = "Caja y Egresos Admin", description = "Control de ingresos por cobranza y egresos operativos/mantenimiento con comprobantes fiscales")
public class CajaCondominioController {

    public static final String FIELD_CREATED_AT = "createdAt";
    public static final String FIELD_FECHA_MOVIMIENTO = "fechaMovimiento";
    public static final String FIELD_MONTO = "monto";

    private final CajaCondominioService cajaService;

    @PostMapping("/movimientos")
    @PreAuthorize("hasAuthority('caja_movimientos:create')")
    @Operation(summary = "Registrar movimiento de caja (Ingreso o Egreso con factura)", description = "Permite a la administración registrar pagos a proveedores de servicios o ingresos extraordinarios.", security = @SecurityRequirement(name = "BearerAuth"))
    @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Movimiento registrado exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos de movimiento inválidos", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
    })
    public ResponseEntity<ApiResponse<MovimientoCajaResponseDTO>> registrarMovimiento(
            @Valid @RequestBody MovimientoCajaRequestDTO requestDTO,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {
        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

        MovimientoCajaResponseDTO response = cajaService.registrarMovimiento(requestDTO, tenantId, usuarioId);

        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                response,
                CondominioErrorCode.SUCCESS_CAJA.getCodError(),
                CondominioErrorCode.SUCCESS_CAJA.getDefaultMessage()));
    }

    @PostMapping("/traspasos")
    @PreAuthorize("hasAuthority('caja_movimientos:create')")
    @Operation(summary = "Registrar traspaso interno entre BANCO y CAJA_CHICA", description = "Genera dos asientos enlazados (esTraspaso=true) para mover dinero entre banco y efectivo sin alterar el saldo global ni inflar los reportes de ingresos/egresos.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<List<MovimientoCajaResponseDTO>>> registrarTraspaso(
            @Valid @RequestBody TraspasoCajaRequestDTO requestDTO,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {
        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

        List<MovimientoCajaResponseDTO> response = cajaService.registrarTraspaso(requestDTO, tenantId, usuarioId);

        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                response,
                CondominioErrorCode.SUCCESS_CAJA.getCodError(),
                "Traspaso entre fondos registrado exitosamente."));
    }

    @PutMapping("/movimientos/{id}")
    @PreAuthorize("hasAuthority('caja_movimientos:update')")
    @Operation(summary = "Actualizar movimiento de caja existente", description = "Modifica los datos de un movimiento registrado en el ledger de caja.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<MovimientoCajaResponseDTO>> actualizarMovimiento(
            @PathVariable UUID id,
            @Valid @RequestBody MovimientoCajaRequestDTO requestDTO,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {
        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

        MovimientoCajaResponseDTO response = cajaService.actualizarMovimiento(id, requestDTO, tenantId, usuarioId);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                CondominioErrorCode.SUCCESS_CAJA.getCodError(),
                "Movimiento de caja actualizado exitosamente."));
    }

    @DeleteMapping("/movimientos/{id}")
    @PreAuthorize("hasAuthority('caja_movimientos:delete')")
    @Operation(summary = "Eliminar o anular movimiento de caja", description = "Elimina un movimiento de caja para que no sea considerado en el balance ni en el resumen financiero.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<Void>> eliminarMovimiento(
            @PathVariable UUID id,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {
        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

        cajaService.eliminarMovimiento(id, tenantId, usuarioId);

        return ResponseEntity.ok(ApiResponse.success(
                null,
                CondominioErrorCode.SUCCESS_CAJA.getCodError(),
                "Movimiento de caja eliminado exitosamente."));
    }

    @GetMapping("/movimientos/{id}")
    @PreAuthorize("hasAuthority('caja_movimientos:read')")
    @Operation(summary = "Obtener detalle de un movimiento de caja por ID", description = "Consulta la información completa de un movimiento y URLs de XML/PDF de factura.", security = @SecurityRequirement(name = "BearerAuth"))
    @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Movimiento encontrado"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Movimiento no encontrado", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
    })
    public ResponseEntity<ApiResponse<MovimientoCajaResponseDTO>> obtenerMovimientoPorId(
            @PathVariable UUID id,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {
        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        MovimientoCajaResponseDTO response = cajaService.obtenerMovimientoPorId(id, tenantId);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                CondominioErrorCode.SUCCESS_CAJA.getCodError(),
                CondominioErrorCode.SUCCESS_CAJA.getDefaultMessage()));
    }

    @GetMapping("/movimientos")
    @PreAuthorize("hasAuthority('caja_movimientos:read')")
    @Operation(summary = "Listar movimientos de caja con filtros, búsqueda libre y paginación", description = "Consulta ingresos y egresos del condominio filtrando por tipo, categoría, rango de fechas o texto libre (concepto, categoría, proveedor o folio de factura), con ordenamiento por fechaMovimiento, createdAt o monto.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<Page<MovimientoCajaResponseDTO>>> listarMovimientos(
            @RequestParam(name = "tipo", required = false) TipoMovimientoCaja tipo,
            @RequestParam(name = "fondo", required = false) FondoCaja fondo,
            @RequestParam(name = "categoria", required = false) String categoria,
            @RequestParam(name = "fechaInicio", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(name = "fechaFin", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            @RequestParam(name = "search", required = false) String search,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size,
            @RequestParam(name = "sortBy", defaultValue = FIELD_FECHA_MOVIMIENTO) String sortBy,
            @RequestParam(name = "direction", defaultValue = "DESC") String direction,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {
        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);

        Sort.Direction dir = "ASC".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        String validSort = (FIELD_CREATED_AT.equals(sortBy) || FIELD_FECHA_MOVIMIENTO.equals(sortBy) || FIELD_MONTO.equals(sortBy))
                ? sortBy
                : FIELD_FECHA_MOVIMIENTO;
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by(dir, validSort));

        Page<MovimientoCajaResponseDTO> response = cajaService.listarMovimientos(tipo, fondo, categoria, fechaInicio, fechaFin, search, tenantId, pageable);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                CondominioErrorCode.SUCCESS_CAJA.getCodError(),
                "Listado de movimientos de caja recuperado exitosamente."));
    }

    @GetMapping("/resumen")
    @PreAuthorize("hasAuthority('caja_resumen:read')")
    @Operation(summary = "Obtener balance y resumen financiero de caja con filtros por fechas", description = "Calcula total de ingresos, egresos y balance neto general o acotado a un rango de fechas.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<ResumenFinancieroCajaDTO>> obtenerResumenFinanciero(
            @RequestParam(name = "fechaInicio", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
            @RequestParam(name = "fechaFin", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {
        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        ResumenFinancieroCajaDTO response = cajaService.obtenerResumenFinanciero(fechaInicio, fechaFin, tenantId);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                CondominioErrorCode.SUCCESS_CAJA.getCodError(),
                "Resumen financiero de caja calculado exitosamente."));
    }
}
