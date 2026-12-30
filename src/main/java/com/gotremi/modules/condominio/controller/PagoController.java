package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.core.response.ErrorNotificationResponse;
import com.gotremi.core.security.AdminAuthorityEvaluator;
import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.enums.EstatusPago;
import com.gotremi.modules.condominio.enums.MetodoPago;
import com.gotremi.modules.condominio.enums.TipoOperacionPago;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.service.PagoService;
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
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/condominio/pagos")
@RequiredArgsConstructor
@Tag(name = "Pagos y Pasarelas", description = "Endpoints para Checkout Pro Mercado Pago, transferencias SPEI y conciliación de pagos")
public class PagoController {

        public static final String FIELD_CREATED_AT = "createdAt";
        public static final String FIELD_FECHA_OPERACION = "fechaOperacion";

        private final PagoService pagoService;

        @PostMapping("/checkout-pro")
        @PreAuthorize("hasAuthority('pago:create')")
        @Operation(summary = "Crear preferencia de pago Checkout Pro (Mercado Pago)", description = "Genera una sesión de pago en Mercado Pago para liquidar cargos pendientes o recargar saldo a favor.", security = @SecurityRequirement(name = "BearerAuth"))
        @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Preferencia creada exitosamente"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos de pago inválidos", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class))),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Pasarela no configurada", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
        })
        public ResponseEntity<ApiResponse<PreferenciaPagoResponseDTO>> crearPreferenciaCheckoutPro(
                        @Valid @RequestBody CrearPreferenciaPagoRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = esAdministradorPagos(authentication);

                PreferenciaPagoResponseDTO response = pagoService.crearPreferenciaCheckoutPro(requestDTO, tenantId,
                                usuarioId, esAdmin);

                return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                                response,
                                CondominioErrorCode.SUCCESS_PAGO.getCodError(),
                                "Preferencia de pago Checkout Pro creada exitosamente."));
        }

        @PostMapping("/offline")
        @PreAuthorize("hasAuthority('registro_pago:create')")
        @Operation(summary = "Registrar comprobante de pago offline (SPEI, Ventanilla, Efectivo)", description = "Permite al residente o administrador registrar una transferencia SPEI o depósito en ventanilla (con comprobante obligatorio) para conciliación, o al administrador registrar un pago en efectivo (comprobante opcional, conciliado automáticamente).", security = @SecurityRequirement(name = "BearerAuth"))
        @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Pago registrado exitosamente"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos de comprobante, cargos o monto inválidos", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class))),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Sin permisos para registrar efectivo administrativo o operar sobre la vivienda", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
        })
        public ResponseEntity<ApiResponse<PagoResponseDTO>> registrarPagoOffline(
                        @Valid @RequestBody PagoOfflineRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = authentication != null && authentication.getAuthorities().stream()
                                .anyMatch(a -> "admin_pago_conciliar:update".equals(a.getAuthority()));

                PagoResponseDTO response = pagoService.registrarPagoOffline(requestDTO, tenantId, usuarioId, esAdmin);

                String msg = response.getEstatusPago() == EstatusPago.APROBADO
                                ? "Pago en efectivo registrado y conciliado exitosamente."
                                : "Pago offline registrado exitosamente. En espera de conciliación.";

                return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                                response,
                                CondominioErrorCode.SUCCESS_PAGO.getCodError(),
                                msg));
        }

        @PutMapping("/{pagoId}/conciliar")
        @PreAuthorize("hasAuthority('admin_pago_conciliar:update')")
        @Operation(summary = "Conciliar o rechazar comprobante de pago manualmente", description = "El administrador valida el comprobante SPEI o depósito y aprueba el pago, amortizando los cargos correspondientes y registrando el ingreso en caja.", security = @SecurityRequirement(name = "BearerAuth"))
        @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Pago conciliado o rechazado"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Pago no encontrado", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class))),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "El pago ya fue conciliado", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
        })
        public ResponseEntity<ApiResponse<PagoResponseDTO>> conciliarPagoManual(
                        @PathVariable UUID pagoId,
                        @Valid @RequestBody ConciliacionManualRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                PagoResponseDTO response = pagoService.conciliarPagoManual(pagoId, requestDTO, tenantId, usuarioId);

                String msg = Boolean.TRUE.equals(requestDTO.getAprobado())
                                ? "Pago conciliado y aplicado exitosamente a las cuentas del condominio."
                                : "Comprobante de pago rechazado.";

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_PAGO.getCodError(),
                                msg));
        }

        @GetMapping("/mis-pagos")
        @PreAuthorize("hasAuthority('mi_pago:read') or hasAuthority('transaccion_pago:read')")
        @Operation(summary = "Listar el historial de pagos del residente autenticado", description = "Permite al residente autenticado consultar su historial de pagos (de todas sus casas asociadas o filtrado por una casa específica), con soporte para búsqueda libre (folio, casa, referencia o SPEI), rango de fechas, estatus y paginación.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<PagoResponseDTO>>> listarMisPagos(
                        @RequestParam(name = "casaId", required = false) UUID casaId,
                        @RequestParam(name = "estatus", required = false) EstatusPago estatus,
                        @RequestParam(name = "fechaInicio", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
                        @RequestParam(name = "fechaFin", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
                        @RequestParam(name = "search", required = false) String search,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @RequestParam(name = "sortBy", defaultValue = FIELD_FECHA_OPERACION) String sortBy,
                        @RequestParam(name = "direction", defaultValue = "DESC") String direction,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                Sort.Direction dir = "ASC".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
                String validSort = (FIELD_CREATED_AT.equals(sortBy) || FIELD_FECHA_OPERACION.equals(sortBy)) ? sortBy
                                : FIELD_FECHA_OPERACION;
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(dir, validSort));

                Page<PagoResponseDTO> response = pagoService.listarMisPagos(usuarioId, casaId, estatus, fechaInicio, fechaFin, search, tenantId, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_PAGO.getCodError(),
                                "Historial de pagos del residente recuperado exitosamente."));
        }

        @GetMapping("/{pagoId}")
        @PreAuthorize("hasAuthority('detalle_pago:read') or hasAuthority('mi_pago:read')")
        @Operation(summary = "Consultar detalle de un pago por ID", description = "Recupera la información completa de una transacción, desglose de cargos y comprobante.", security = @SecurityRequirement(name = "BearerAuth"))
        @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Detalle de pago obtenido"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Pago no encontrado", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
        })
        public ResponseEntity<ApiResponse<PagoResponseDTO>> obtenerPagoPorId(
                        @PathVariable UUID pagoId,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = esAdministradorPagos(authentication);
                PagoResponseDTO response = pagoService.obtenerPagoPorId(pagoId, tenantId, usuarioId, esAdmin);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_PAGO.getCodError(),
                                CondominioErrorCode.SUCCESS_PAGO.getDefaultMessage()));
        }

        @PostMapping("/{pagoId}/verificar-pasarela")
        @PreAuthorize("hasAuthority('detalle_pago:read') or hasAuthority('mi_pago:read') or hasAuthority('pago:create')")
        @Operation(summary = "Verificar y conciliar pago con pasarela bajo demanda (On-Demand Reconciler)", description = "Consulta directamente la API oficial de Mercado Pago para verificar el estado de la transacción y auto-conciliar el pago sin depender del webhook.", security = @SecurityRequirement(name = "BearerAuth"))
        @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Pago verificado y actualizado con la pasarela"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Pago no encontrado", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class))),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502", description = "Error de comunicación con la pasarela", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
        })
        public ResponseEntity<ApiResponse<PagoResponseDTO>> verificarEstadoPasarela(
                        @PathVariable UUID pagoId,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = esAdministradorPagos(authentication);

                PagoResponseDTO response = pagoService.verificarYConciliarConPasarela(pagoId, tenantId, usuarioId, esAdmin);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_PAGO.getCodError(),
                                "Estado de pago verificado con pasarela exitosamente."));
        }

        @GetMapping("/{pagoId}/pdf")
        @PreAuthorize("hasAuthority('comprobante_pago:read') or hasAuthority('mi_pago:read')")
        @Operation(summary = "Descargar o previsualizar comprobante oficial de pago en PDF", description = "Genera el comprobante oficial de cobranza en formato PDF con desglose de cargos, método de pago y sello digital.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<byte[]> descargarComprobantePagoPdf(
                        @PathVariable UUID pagoId,
                        @RequestParam(name = "download", defaultValue = "false") boolean download,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = esAdministradorPagos(authentication);
                byte[] pdfBytes = pagoService.generarPdfComprobantePago(pagoId, tenantId, usuarioId, esAdmin);

                String disposition = download ? "attachment" : "inline";
                String filename = "Comprobante_Pago_" + pagoId + ".pdf";

                org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
                headers.setContentType(org.springframework.http.MediaType.APPLICATION_PDF);
                headers.setContentDisposition(org.springframework.http.ContentDisposition.builder(disposition)
                                .filename(filename)
                                .build());

                return ResponseEntity.ok()
                                .headers(headers)
                                .body(pdfBytes);
        }

        @GetMapping("/kpis")
        @PreAuthorize("hasAuthority('admin_transaccion_pago:read')")
        @Operation(summary = "Consultar KPIs globales agregados de transacciones de pago", description = "Obtiene en una sola consulta agregada los totales y conteos globales de pagos aprobados, pendientes por conciliar, Mercado Pago, rechazados y total de transacciones del condominio.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<PagoKpiResponseDTO>> obtenerKpisPagos(
                        @Parameter(description = "Filtrar KPIs para una vivienda específica (opcional)") @RequestParam(name = "casaId", required = false) UUID casaId,
                        @Parameter(description = "Fecha inicial por fechaOperacion (YYYY-MM-DD, inclusive)") @RequestParam(name = "fechaInicio", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
                        @Parameter(description = "Fecha final por fechaOperacion (YYYY-MM-DD, inclusive)") @RequestParam(name = "fechaFin", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);

                PagoKpiResponseDTO response = pagoService.obtenerKpisPagos(tenantId, casaId, fechaInicio, fechaFin);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_PAGO.getCodError(),
                                "KPIs de transacciones de pago calculados exitosamente."));
        }

        @GetMapping
        @PreAuthorize("hasAuthority('admin_transaccion_pago:read')")
        @Operation(summary = "Listar transacciones de pago con paginación y filtros avanzados", description = "Permite filtrar pagos por casa, estatus, método de pago, tipo de operación, rango de fechas y búsqueda libre (folio, casa, calle/manzana, referencia bancaria, clave SPEI, banco origen, ID de pasarela o concepto de cargo).", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<PagoResponseDTO>>> listarPagos(
                        @RequestParam(name = "casaId", required = false) UUID casaId,
                        @RequestParam(name = "estatus", required = false) EstatusPago estatus,
                        @RequestParam(name = "estatusPago", required = false) EstatusPago estatusPago,
                        @RequestParam(name = "metodoPago", required = false) MetodoPago metodoPago,
                        @RequestParam(name = "tipoOperacion", required = false) TipoOperacionPago tipoOperacion,
                        @RequestParam(name = "fechaInicio", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaInicio,
                        @RequestParam(name = "fechaFin", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaFin,
                        @RequestParam(name = "search", required = false) String search,
                        @RequestParam(name = "query", required = false) String query,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @RequestParam(name = "sortBy", defaultValue = FIELD_FECHA_OPERACION) String sortBy,
                        @RequestParam(name = "direction", defaultValue = "DESC") String direction,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);

                EstatusPago estatusEfectivo = estatus != null ? estatus : estatusPago;
                String searchEfectivo = (search != null && !search.isBlank()) ? search.trim()
                                : ((query != null && !query.isBlank()) ? query.trim() : null);

                Sort.Direction dir = "ASC".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
                String validSort = (FIELD_CREATED_AT.equals(sortBy) || FIELD_FECHA_OPERACION.equals(sortBy)) ? sortBy
                                : FIELD_FECHA_OPERACION;
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(dir, validSort));

                Page<PagoResponseDTO> response = pagoService.listarPagos(
                                casaId, estatusEfectivo, metodoPago, tipoOperacion, fechaInicio, fechaFin,
                                searchEfectivo, tenantId, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_PAGO.getCodError(),
                                "Listado de transacciones de pago recuperado exitosamente."));
        }

        private boolean esAdministradorPagos(Authentication authentication) {
                if (AdminAuthorityEvaluator.isAdmin(authentication)) {
                        return true;
                }
                return authentication != null && authentication.getAuthorities().stream()
                                .anyMatch(a -> "admin_pago_conciliar:update".equals(a.getAuthority())
                                                || "admin_transaccion_pago:read".equals(a.getAuthority()));
        }
}
