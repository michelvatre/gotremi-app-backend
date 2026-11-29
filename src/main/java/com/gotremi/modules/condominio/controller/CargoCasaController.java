package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.core.response.ErrorNotificationResponse;
import com.gotremi.modules.condominio.dto.CargoCasaRequestDTO;
import com.gotremi.modules.condominio.dto.CargoCasaResponseDTO;
import com.gotremi.modules.condominio.dto.CargoKpiResponseDTO;
import com.gotremi.modules.condominio.dto.CargoMasivoRequestDTO;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.service.CargoCasaService;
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
@RequestMapping("/api/v1/condominio/cargos")
@RequiredArgsConstructor
@Tag(name = "Condominio - Finanzas y Cargos", description = "Emisión, cobranza, amortización y control de cuentas por cobrar por casa")
public class CargoCasaController {

        public static final String FIELD_FECHA_VENCIMIENTO = "fechaVencimiento";

        private final CargoCasaService cargoCasaService;
        private final com.gotremi.modules.condominio.service.EmisionAutomaticaCargosService emisionAutomaticaCargosService;
        private final com.gotremi.modules.condominio.service.CargoEvidenciaCleanupService cargoEvidenciaCleanupService;

        @PostMapping
        @PreAuthorize("hasAuthority('admin_casa_cargos:create')")
        @Operation(summary = "Emitir cargo individual a una casa", description = "Genera una cuenta por cobrar a una casa. Soporta selección de concepto del catálogo (auto-infiere tipo, tarifa fija o editable y fecha de vencimiento) o cargo extraordinario manual ad-hoc.", security = @SecurityRequirement(name = "BearerAuth"))
        @ApiResponses({
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Cargo emitido exitosamente"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos de cargo inválidos", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
        })
        public ResponseEntity<ApiResponse<CargoCasaResponseDTO>> emitirCargo(
                        @Valid @RequestBody CargoCasaRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                CargoCasaResponseDTO response = cargoCasaService.emitirCargoIndividual(requestDTO, tenantId, usuarioId);

                return ResponseEntity
                                .status(HttpStatus.CREATED)
                                .body(ApiResponse.created(
                                                response,
                                                CondominioErrorCode.SUCCESS_CARGO.getCodError(),
                                                "Cargo emitido exitosamente."));
        }

        @PostMapping("/masivo")
        @PreAuthorize("hasAuthority('admin_casa_cargos:create')")
        @Operation(summary = "Emisión masiva de cargos periódicos", description = "Genera cargos a todas las casas activas del condominio. Admite conceptoId del catálogo o parámetros manuales directos.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Map<String, Object>>> emitirCargosMasivos(
                        @Valid @RequestBody CargoMasivoRequestDTO requestDTO,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                int totalGenerados = cargoCasaService.emitirCargosMasivos(requestDTO, tenantId, usuarioId);

                return ResponseEntity
                                .status(HttpStatus.CREATED)
                                .body(ApiResponse.created(
                                                Map.of("totalCargosEmitidos", totalGenerados, "periodo",
                                                                requestDTO.periodoMes() + "/"
                                                                                + requestDTO.periodoAnio()),
                                                CondominioErrorCode.SUCCESS_CARGO.getCodError(),
                                                String.format("Emisión masiva completada: %d cargos generados.",
                                                                totalGenerados)));
        }

        @PostMapping("/reconciliar-recurrentes")
        @PreAuthorize("hasAuthority('admin_casa_cargos:create')")
        @Operation(summary = "Reconciliar y emitir cuotas recurrentes automáticas", description = "Evalúa los conceptos recurrentes activos del condominio (mantenimiento mensual/anual) y genera las cuotas pendientes del período en curso. Bloquea fechas futuras o de otros períodos.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Map<String, Object>>> reconciliarCargosRecurrentes(
                        @RequestParam(value = "fechaReferencia", required = false) java.time.LocalDate fechaReferencia,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                java.time.LocalDate hoyServidor = java.time.LocalDate.now(java.time.ZoneId.of("America/Mexico_City"));
                java.time.LocalDate fecha = fechaReferencia != null ? fechaReferencia : hoyServidor;

                if (fecha.isAfter(hoyServidor)
                                || !java.time.YearMonth.from(fecha).equals(java.time.YearMonth.from(hoyServidor))) {
                        log.warn("ALERTA DE SEGURIDAD: Intento bloqueado de reconciliación recurrente fuera del período en curso. usuarioId={}, tenantId={}, fechaSolicitada={}, hoyServidor={}",
                                        usuarioId, tenantId, fecha, hoyServidor);
                        throw new com.gotremi.modules.condominio.exception.CondominioException(
                                        CondominioErrorCode.ERR_CARGO_PERIODO_RECURRENTE_NO_PERMITIDO);
                }

                int totalGenerados = emisionAutomaticaCargosService.reconciliarYEmitirCargosRecurrentes(fecha,
                                tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                Map.of("totalCargosEmitidos", totalGenerados, "fechaEvaluacion", fecha),
                                CondominioErrorCode.SUCCESS_CARGO.getCodError(),
                                String.format("Reconciliación completada: %d cargos recurrentes generados.",
                                                totalGenerados)));
        }

        @PutMapping("/{id}")
        @PreAuthorize("hasAuthority('admin_casa_cargos:update')")
        @Operation(summary = "Actualizar cargo existente", description = "Modifica los datos de un cargo pendiente o ajusta montos y fechas de vencimiento.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<CargoCasaResponseDTO>> actualizarCargo(
                        @PathVariable("id") UUID id,
                        @Valid @RequestBody CargoCasaRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                CargoCasaResponseDTO response = cargoCasaService.actualizarCargo(id, requestDTO, tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_CARGO.getCodError(),
                                "Cargo actualizado exitosamente."));
        }

        @GetMapping({"/resumen", "/kpis"})
        @PreAuthorize("hasAuthority('admin_casa_cargos:read')")
        @Operation(summary = "Resumen de indicadores clave (KPIs) de cobranza", description = "Calcula los totales financieros globales (total emitido, pendiente cobro, cartera vencida, recaudado y conteos) según los filtros aplicados.", security = @SecurityRequirement(name = "BearerAuth"))
        @ApiResponses(value = {
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "KPIs calculados exitosamente"),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "No autenticado", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class))),
                        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Permisos insuficientes", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
        })
        public ResponseEntity<ApiResponse<CargoKpiResponseDTO>> obtenerKpisCargos(
                        @RequestParam(value = "casaId", required = false) UUID casaId,
                        @RequestParam(value = "tipoCargo", required = false) TipoCargo tipoCargo,
                        @RequestParam(value = "anio", required = false) Integer anio,
                        @RequestParam(value = "mes", required = false) Integer mes,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                CargoKpiResponseDTO response = cargoCasaService.obtenerKpisCargos(tenantId, casaId, tipoCargo, anio, mes);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_CARGO.getCodError(),
                                "KPIs de cobranza obtenidos exitosamente."));
        }

        @GetMapping("/{id}")
        @PreAuthorize("hasAuthority('admin_casa_cargos:read')")
        @Operation(summary = "Consultar cargo por ID", description = "Obtiene los detalles y estatus de amortización de un cargo específico.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<CargoCasaResponseDTO>> obtenerCargoPorId(
                        @PathVariable("id") UUID id,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                CargoCasaResponseDTO response = cargoCasaService.obtenerCargoPorId(id, tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_CARGO.getCodError(),
                                "Detalle de cargo obtenido exitosamente."));
        }

        @GetMapping
        @PreAuthorize("hasAuthority('admin_casa_cargos:read')")
        @Operation(summary = "Listar cargos paginados con filtros y búsqueda por folio de pago", description = "Consulta las cuentas por cobrar con paginación y filtros por casa, estado, tipo, período o búsqueda libre (folio de pago PAG-..., concepto o número de casa).", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<CargoCasaResponseDTO>>> listarCargos(
                        @RequestParam(value = "casaId", required = false) UUID casaId,
                        @RequestParam(value = "estatus", required = false) EstatusCargo estatus,
                        @RequestParam(value = "tipoCargo", required = false) TipoCargo tipoCargo,
                        @RequestParam(value = "anio", required = false) Integer anio,
                        @RequestParam(value = "mes", required = false) Integer mes,
                        @Parameter(description = "Búsqueda por folio de pago (ej. PAG-20261124-AD42E984), concepto o número de casa") @RequestParam(value = "search", required = false) String search,
                        @Parameter(description = "Alias opcional para filtrar por folio de pago") @RequestParam(value = "folioPago", required = false) String folioPago,
                        @RequestParam(value = "page", defaultValue = "0") int page,
                        @RequestParam(value = "size", defaultValue = "20") int size,
                        @RequestParam(value = "sortDir", defaultValue = "DESC") String sortDir,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                String criterioBusqueda = (search != null && !search.isBlank()) ? search.trim()
                                : ((folioPago != null && !folioPago.isBlank()) ? folioPago.trim() : null);
                Sort.Direction direction = "ASC".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(direction, FIELD_FECHA_VENCIMIENTO));

                Page<CargoCasaResponseDTO> response = cargoCasaService.listarCargosPaginado(
                                tenantId, casaId, estatus, tipoCargo, anio, mes, criterioBusqueda, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_CARGO.getCodError(),
                                "Listado de cargos obtenido exitosamente."));
        }

        @DeleteMapping("/{id}")
        @PreAuthorize("hasAuthority('admin_casa_cargos:delete')")
        @Operation(summary = "Cancelar cargo", description = "Cancela un cargo pendiente o vencido y recalcula el adeudo de la casa.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Void>> cancelarCargo(
                        @PathVariable("id") UUID id,
                        @RequestParam(value = "motivo", defaultValue = "Cancelación administrativa") String motivo,
                        @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {

                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                cargoCasaService.cancelarCargo(id, tenantId, usuarioId, motivo);

                return ResponseEntity.ok(ApiResponse.success(
                                null,
                                CondominioErrorCode.SUCCESS_CARGO.getCodError(),
                                "Cargo cancelado exitosamente."));
        }

        @PostMapping("/mantenimiento/purgar-evidencias")
        @PreAuthorize("hasAuthority('admin_casa_cargos:delete')")
        @Operation(summary = "Ejecutar purga manual de evidencias en storage", description = "Elimina de Cloudflare R2 las evidencias de cargos liquidados (>30 días) y archivos huérfanos sin asociar (>24 horas).", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> purgarEvidenciasManual(
                        @RequestParam(value = "diasPagados", defaultValue = "30") int diasPagados,
                        @RequestParam(value = "horasFantasma", defaultValue = "24") int horasFantasma,
                        Authentication authentication) {

                int purgadosPagados = cargoEvidenciaCleanupService.purgarEvidenciasCargosPagadosAntiguos(diasPagados);
                int purgadosFantasmas = cargoEvidenciaCleanupService.purgarArchivosFantasmaSinReferencia(horasFantasma);

                return ResponseEntity.ok(ApiResponse.success(
                                java.util.Map.of(
                                                "evidenciasPagadasPurgadas", purgadosPagados,
                                                "archivosFantasmaPurgados", purgadosFantasmas,
                                                "totalArchivosLiberados", purgadosPagados + purgadosFantasmas
                                ),
                                CondominioErrorCode.SUCCESS_CARGO.getCodError(),
                                "Mantenimiento y purga de evidencias en storage ejecutado exitosamente."));
        }
}
