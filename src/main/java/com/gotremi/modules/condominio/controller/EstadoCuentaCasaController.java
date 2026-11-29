package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.core.response.ErrorNotificationResponse;
import com.gotremi.modules.condominio.dto.EstadoCuentaCasaDTO;
import com.gotremi.modules.condominio.dto.SaldoAbonoRequestDTO;
import com.gotremi.modules.condominio.dto.SaldoAjusteManualRequestDTO;
import com.gotremi.modules.condominio.dto.SaldoDevolucionRequestDTO;
import com.gotremi.modules.condominio.dto.SaldoMovimientoResponseDTO;
import com.gotremi.modules.condominio.dto.SaldoReversaRequestDTO;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.enums.TipoMovimientoSaldo;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.service.SaldoCasaService;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/condominio/cuentas")
@RequiredArgsConstructor
@Tag(name = "Condominio - Estados de Cuenta y Saldo a Favor", description = "Monedero prepago, amortizaciones automáticas y estado financiero por casa")
public class EstadoCuentaCasaController {

        public static final String FIELD_FECHA_MOVIMIENTO = "fechaMovimiento";

        private final SaldoCasaService saldoCasaService;

        @PostMapping("/abono-saldo")
        @PreAuthorize("hasAuthority('admin_abono_saldo_casa:create')")
        @Operation(summary = "Abonar a saldo a favor de una casa", description = "Abona fondos anticipados al monedero y amortiza cargos pendientes automáticamente en orden FIFO.", security = @SecurityRequirement(name = "BearerAuth"))
        @ApiResponses({
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Abono aplicado exitosamente"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Monto de abono inválido", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
        })
        public ResponseEntity<ApiResponse<SaldoMovimientoResponseDTO>> abonarSaldo(
                        @Valid @RequestBody SaldoAbonoRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                SaldoMovimientoResponseDTO response = saldoCasaService.abonarSaldoAFavor(requestDTO, tenantId,
                                usuarioId);

                return ResponseEntity
                                .status(HttpStatus.CREATED)
                                .body(ApiResponse.created(
                                                response,
                                                CondominioErrorCode.SUCCESS_SALDO.getCodError(),
                                                "Abono a saldo a favor registrado exitosamente y cargos amortizados."));
        }

        @PostMapping("/abonos/{abonoId}/reversar")
        @PreAuthorize("hasAuthority('admin_abono_saldo_casa:delete')")
        @Operation(summary = "Reversar un abono a saldo a favor erróneo (Auditoría e Inmutabilidad)", description = "Anula contablemente un abono previo, revierte el saldo a favor de la casa y reapertura cargos que hayan sido amortizados automáticamente.", security = @SecurityRequirement(name = "BearerAuth"))
        @ApiResponses({
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Reversa contable aplicada exitosamente"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Motivo de reversa ausente o inválido", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class))),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Abono no encontrado", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class))),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "El abono ya fue reversado previamente o no es de tipo ABONO", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
        })
        public ResponseEntity<ApiResponse<SaldoMovimientoResponseDTO>> reversarAbono(
                        @PathVariable UUID abonoId,
                        @Valid @RequestBody SaldoReversaRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                SaldoMovimientoResponseDTO response = saldoCasaService.reversarAbono(abonoId, requestDTO, tenantId,
                                usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_SALDO.getCodError(),
                                "Reversa contable de abono aplicada exitosamente."));
        }

        @PostMapping("/devolucion-saldo")
        @PreAuthorize("hasAuthority('admin_devolucion_saldo_casa:create')")
        @Operation(summary = "Registrar devolución o reembolso de saldo a favor", description = "Deduce fondos de la bolsa de saldo a favor de una casa para reintegrar dinero al condómino por transferencia o cheque.", security = @SecurityRequirement(name = "BearerAuth"))
        @ApiResponses({
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Devolución registrada exitosamente"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos de devolución inválidos", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class))),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "El monto excede el saldo a favor disponible", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
        })
        public ResponseEntity<ApiResponse<SaldoMovimientoResponseDTO>> devolverSaldo(
                        @Valid @RequestBody SaldoDevolucionRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                SaldoMovimientoResponseDTO response = saldoCasaService.devolverSaldoAFavor(requestDTO, tenantId,
                                usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_SALDO.getCodError(),
                                "Devolución de saldo a favor registrada exitosamente."));
        }

        @PostMapping("/ajuste-saldo")
        @PreAuthorize("hasAuthority('admin_ajuste_saldo_casa:create')")
        @Operation(summary = "Registrar ajuste contable manual de saldo a favor (Crédito o Débito)", description = "Aplica bonificaciones extraordinarias (crédito) o deducciones correctivas (débito) acordadas por la administración.", security = @SecurityRequirement(name = "BearerAuth"))
        @ApiResponses({
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Ajuste contable aplicado exitosamente"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos de ajuste inválidos", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class))),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Saldo insuficiente para aplicar débito", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
        })
        public ResponseEntity<ApiResponse<SaldoMovimientoResponseDTO>> ajustarSaldo(
                        @Valid @RequestBody SaldoAjusteManualRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                SaldoMovimientoResponseDTO response = saldoCasaService.ajustarSaldoManual(requestDTO, tenantId,
                                usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_SALDO.getCodError(),
                                "Ajuste contable de saldo aplicado exitosamente."));
        }

        @GetMapping("/mi-cuenta")
        @PreAuthorize("hasAuthority('mi_estado_cuenta:read')")
        @Operation(summary = "Consultar estado de cuenta del residente autenticado", description = "Obtiene el estado de cuenta integral de la casa especificada o de la casa predeterminada/favorita asociada al residente en sesión, con soporte de paginación y búsqueda tanto en cargos como en movimientos de saldo a favor.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<EstadoCuentaCasaDTO>> consultarMiEstadoCuenta(
                        @Parameter(description = "Identificador de la casa a consultar (opcional)") @RequestParam(name = "casaId", required = false) UUID casaId,
                        @Parameter(description = "Búsqueda libre en cargos por concepto, clave, nombre o folio de pago") @RequestParam(name = "search", required = false) String search,
                        @Parameter(description = "Alias de búsqueda libre en cargos") @RequestParam(name = "query", required = false) String query,
                        @Parameter(description = "Filtro por tipo de cargo (ORDINARIO, EXTRAORDINARIO, MULTA, RECARGO_MORA, CONVENIO)") @RequestParam(name = "tipoCargo", required = false) TipoCargo tipoCargo,
                        @Parameter(description = "Filtro por estatus del cargo (por defecto PENDIENTE, PAGADO_PARCIAL y VENCIDO)") @RequestParam(name = "estatusCargo", required = false) EstatusCargo estatusCargo,
                        @Parameter(description = "Filtro por año del periodo del cargo") @RequestParam(name = "anio", required = false) Integer anio,
                        @Parameter(description = "Filtro por mes del periodo del cargo (1-12)") @RequestParam(name = "mes", required = false) Integer mes,
                        @Parameter(description = "Página de cargos (0-indexed)") @RequestParam(name = "cargosPage", defaultValue = "0") int cargosPage,
                        @Parameter(description = "Tamaño de página de cargos") @RequestParam(name = "cargosSize", defaultValue = "20") int cargosSize,
                        @Parameter(description = "Filtro por tipo de movimiento de saldo a favor (ABONO, CARGO, DEVOLUCION, AJUSTE)") @RequestParam(name = "tipoMovimiento", required = false) TipoMovimientoSaldo tipoMovimiento,
                        @Parameter(description = "Búsqueda libre por motivo en movimientos de saldo a favor") @RequestParam(name = "searchMovimiento", required = false) String searchMovimiento,
                        @Parameter(description = "Fecha inicial de movimientos de saldo (YYYY-MM-DD)") @RequestParam(name = "fechaInicio", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
                        @Parameter(description = "Fecha final de movimientos de saldo (YYYY-MM-DD)") @RequestParam(name = "fechaFin", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
                        @Parameter(description = "Página de movimientos de saldo (0-indexed)") @RequestParam(name = "movimientosPage", defaultValue = "0") int movimientosPage,
                        @Parameter(description = "Tamaño de página de movimientos de saldo") @RequestParam(name = "movimientosSize", defaultValue = "10") int movimientosSize,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                String terminoBusquedaCargo = resolverTerminoBusqueda(search, query);

                EstadoCuentaCasaDTO response = saldoCasaService.consultarMiEstadoCuenta(
                                casaId,
                                tenantId,
                                usuarioId,
                                terminoBusquedaCargo,
                                tipoCargo,
                                estatusCargo,
                                anio,
                                mes,
                                cargosPage,
                                cargosSize,
                                tipoMovimiento,
                                searchMovimiento,
                                fechaInicio,
                                fechaFin,
                                movimientosPage,
                                movimientosSize);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_SALDO.getCodError(),
                                "Estado de cuenta del residente consultado exitosamente."));
        }

        @GetMapping("/mi-cuenta/movimientos")
        @PreAuthorize("hasAuthority('mi_estado_cuenta:read')")
        @Operation(summary = "Listar movimientos de saldo a favor del residente autenticado", description = "Consulta el historial paginado y filtrable de movimientos del monedero prepago (saldo a favor) de la casa vinculada al residente.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<SaldoMovimientoResponseDTO>>> listarMisMovimientos(
                        @Parameter(description = "Identificador de la casa a consultar (opcional)") @RequestParam(name = "casaId", required = false) UUID casaId,
                        @RequestParam(value = "tipoMovimiento", required = false) TipoMovimientoSaldo tipoMovimiento,
                        @Parameter(description = "Búsqueda libre por motivo del movimiento") @RequestParam(value = "search", required = false) String search,
                        @Parameter(description = "Alias de búsqueda libre por motivo del movimiento") @RequestParam(value = "query", required = false) String query,
                        @Parameter(description = "Fecha inicial (YYYY-MM-DD)") @RequestParam(value = "fechaInicio", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
                        @Parameter(description = "Fecha final (YYYY-MM-DD)") @RequestParam(value = "fechaFin", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
                        @RequestParam(value = "page", defaultValue = "0") int page,
                        @RequestParam(value = "size", defaultValue = "20") int size,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                String terminoBusqueda = resolverTerminoBusqueda(search, query);
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(Sort.Direction.DESC, FIELD_FECHA_MOVIMIENTO));

                Page<SaldoMovimientoResponseDTO> response = saldoCasaService.listarMisMovimientosSaldo(
                                casaId, tenantId, usuarioId, tipoMovimiento, terminoBusqueda, fechaInicio, fechaFin, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_SALDO.getCodError(),
                                "Movimientos de saldo obtenidos exitosamente."));
        }

        @GetMapping("/mi-cuenta/pdf")
        @PreAuthorize("hasAuthority('mi_estado_cuenta:read')")
        @Operation(summary = "Descargar o previsualizar estado de cuenta en PDF del residente", description = "Genera el PDF del estado de cuenta de la casa especificada o de la vinculada por defecto al usuario en sesión, con soporte para filtrado por año y mes.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<byte[]> descargarMiPdfEstadoCuenta(
                        @Parameter(description = "Identificador de la casa a consultar (opcional)") @RequestParam(name = "casaId", required = false) UUID casaId,
                        @RequestParam(value = "anio", required = false) Integer anio,
                        @RequestParam(value = "mes", required = false) Integer mes,
                        @RequestParam(value = "download", defaultValue = "false") boolean download,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                byte[] pdfBytes = saldoCasaService.generarPdfMiEstadoCuenta(casaId, tenantId, usuarioId, anio, mes);
                String filename = buildPdfFilename("Mi_Estado_Cuenta", anio, mes);
                String disposition = download ? "attachment; filename=\"" + filename + "\""
                                : "inline; filename=\"" + filename + "\"";

                return ResponseEntity.ok()
                                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE)
                                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                                .body(pdfBytes);
        }

        @GetMapping("/casas/{casaId}")
        @PreAuthorize("hasAuthority('admin_estado_cuenta:read')")
        @Operation(summary = "Consultar estado de cuenta consolidado", description = "Obtiene balance de adeudos, saldo a favor, cargos pendientes paginados/filtrados y últimos movimientos del monedero prepago de la casa.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<EstadoCuentaCasaDTO>> consultarEstadoCuenta(
                        @PathVariable("casaId") UUID casaId,
                        @Parameter(description = "Búsqueda libre en cargos por concepto, clave, nombre o folio de pago") @RequestParam(name = "search", required = false) String search,
                        @Parameter(description = "Alias de búsqueda libre en cargos") @RequestParam(name = "query", required = false) String query,
                        @Parameter(description = "Filtro por tipo de cargo (ORDINARIO, EXTRAORDINARIO, MULTA, RECARGO_MORA, CONVENIO)") @RequestParam(name = "tipoCargo", required = false) TipoCargo tipoCargo,
                        @Parameter(description = "Filtro por estatus del cargo (por defecto PENDIENTE, PAGADO_PARCIAL y VENCIDO)") @RequestParam(name = "estatusCargo", required = false) EstatusCargo estatusCargo,
                        @Parameter(description = "Filtro por año del periodo del cargo") @RequestParam(name = "anio", required = false) Integer anio,
                        @Parameter(description = "Filtro por mes del periodo del cargo (1-12)") @RequestParam(name = "mes", required = false) Integer mes,
                        @Parameter(description = "Página de cargos (0-indexed)") @RequestParam(name = "cargosPage", defaultValue = "0") int cargosPage,
                        @Parameter(description = "Tamaño de página de cargos") @RequestParam(name = "cargosSize", defaultValue = "20") int cargosSize,
                        @Parameter(description = "Filtro por tipo de movimiento de saldo a favor (ABONO, CARGO, DEVOLUCION, AJUSTE)") @RequestParam(name = "tipoMovimiento", required = false) TipoMovimientoSaldo tipoMovimiento,
                        @Parameter(description = "Búsqueda libre por motivo en movimientos de saldo a favor") @RequestParam(name = "searchMovimiento", required = false) String searchMovimiento,
                        @Parameter(description = "Fecha inicial de movimientos de saldo (YYYY-MM-DD)") @RequestParam(name = "fechaInicio", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
                        @Parameter(description = "Fecha final de movimientos de saldo (YYYY-MM-DD)") @RequestParam(name = "fechaFin", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
                        @Parameter(description = "Página de movimientos de saldo (0-indexed)") @RequestParam(name = "movimientosPage", defaultValue = "0") int movimientosPage,
                        @Parameter(description = "Tamaño de página de movimientos de saldo") @RequestParam(name = "movimientosSize", defaultValue = "10") int movimientosSize,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                String terminoBusquedaCargo = resolverTerminoBusqueda(search, query);

                EstadoCuentaCasaDTO response = saldoCasaService.consultarEstadoCuentaCasa(
                                casaId,
                                tenantId,
                                terminoBusquedaCargo,
                                tipoCargo,
                                estatusCargo,
                                anio,
                                mes,
                                cargosPage,
                                cargosSize,
                                tipoMovimiento,
                                searchMovimiento,
                                fechaInicio,
                                fechaFin,
                                movimientosPage,
                                movimientosSize);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_SALDO.getCodError(),
                                "Estado de cuenta consultado exitosamente."));
        }

        @GetMapping("/casas/{casaId}/pdf")
        @PreAuthorize("hasAuthority('admin_estado_cuenta:read')")
        @Operation(summary = "Descargar o previsualizar estado de cuenta en PDF de una casa", description = "Genera el PDF del estado de cuenta de una casa específica, con soporte para filtrado por año y mes.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<byte[]> descargarPdfEstadoCuenta(
                        @PathVariable("casaId") UUID casaId,
                        @RequestParam(value = "anio", required = false) Integer anio,
                        @RequestParam(value = "mes", required = false) Integer mes,
                        @RequestParam(value = "download", defaultValue = "false") boolean download,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);

                byte[] pdfBytes = saldoCasaService.generarPdfEstadoCuentaCasa(casaId, tenantId, anio, mes);
                String filename = buildPdfFilename("Estado_Cuenta_" + casaId, anio, mes);
                String disposition = download ? "attachment; filename=\"" + filename + "\""
                                : "inline; filename=\"" + filename + "\"";

                return ResponseEntity.ok()
                                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE)
                                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                                .body(pdfBytes);
        }

        @GetMapping("/casas/{casaId}/movimientos")
        @PreAuthorize("hasAuthority('admin_estado_cuenta:read')")
        @Operation(summary = "Listar movimientos de saldo a favor", description = "Consulta el historial paginado y filtrable de abonos, amortizaciones, devoluciones y ajustes en el monedero prepago de una casa.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<SaldoMovimientoResponseDTO>>> listarMovimientos(
                        @PathVariable("casaId") UUID casaId,
                        @RequestParam(value = "tipoMovimiento", required = false) TipoMovimientoSaldo tipoMovimiento,
                        @Parameter(description = "Búsqueda libre por motivo del movimiento") @RequestParam(value = "search", required = false) String search,
                        @Parameter(description = "Alias de búsqueda libre por motivo del movimiento") @RequestParam(value = "query", required = false) String query,
                        @Parameter(description = "Fecha inicial (YYYY-MM-DD)") @RequestParam(value = "fechaInicio", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
                        @Parameter(description = "Fecha final (YYYY-MM-DD)") @RequestParam(value = "fechaFin", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
                        @RequestParam(value = "page", defaultValue = "0") int page,
                        @RequestParam(value = "size", defaultValue = "20") int size,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                String terminoBusqueda = resolverTerminoBusqueda(search, query);
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(Sort.Direction.DESC, FIELD_FECHA_MOVIMIENTO));

                Page<SaldoMovimientoResponseDTO> response = saldoCasaService.listarMovimientosPorCasa(
                                casaId, tenantId, tipoMovimiento, terminoBusqueda, fechaInicio, fechaFin, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_SALDO.getCodError(),
                                "Movimientos de saldo obtenidos exitosamente."));
        }

        private String resolverTerminoBusqueda(String search, String query) {
                if (search != null && !search.isBlank()) {
                        return search.trim();
                }
                if (query != null && !query.isBlank()) {
                        return query.trim();
                }
                return null;
        }

        private String buildPdfFilename(String prefix, Integer anio, Integer mes) {
                StringBuilder sb = new StringBuilder(prefix);
                if (anio != null) {
                        sb.append("_").append(anio);
                        if (mes != null) {
                                sb.append("_").append(String.format("%02d", mes));
                        }
                }
                sb.append(".pdf");
                return sb.toString();
        }
}
