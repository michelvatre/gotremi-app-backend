package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.modules.condominio.dto.AprobacionLecturasPeriodoRequestDTO;
import com.gotremi.modules.condominio.dto.AprobacionLecturasPeriodoResponseDTO;
import com.gotremi.modules.condominio.dto.BalanceFugaAguaDTO;
import com.gotremi.modules.condominio.dto.HojaCapturaAguaItemDTO;
import com.gotremi.modules.condominio.dto.LecturaAguaIndividualRequestDTO;
import com.gotremi.modules.condominio.dto.LecturaAguaResponseDTO;
import com.gotremi.modules.condominio.dto.MacroLecturaAnteriorDTO;
import com.gotremi.modules.condominio.dto.MacroLecturaRequestDTO;
import com.gotremi.modules.condominio.dto.MacroLecturaResponseDTO;
import com.gotremi.modules.condominio.dto.PeriodoAguaResumenDTO;
import com.gotremi.modules.condominio.dto.RecalculoBorradoresAguaRequestDTO;
import com.gotremi.modules.condominio.dto.RecalculoBorradoresAguaResponseDTO;
import com.gotremi.modules.condominio.dto.TarifaAguaDTO;
import com.gotremi.modules.condominio.enums.EstatusLecturaAgua;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.service.AguaService;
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

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/condominio/admin/agua")
@RequiredArgsConstructor
@Tag(name = "Agua y Medición Admin", description = "Gestión de macro-medidor central, tarifas escalonadas, lecturas por casa y detección de fugas")
public class AguaAdminController {

        public static final String FIELD_CREATED_AT = "createdAt";
        public static final String FIELD_FECHA_LECTURA = "fechaLectura";

        private final AguaService aguaService;

        // ========================================================================
        // 1. TARIFAS DE AGUA
        // ========================================================================

        @PostMapping("/tarifa")
        @PreAuthorize("hasAuthority('tarifa_agua:create')")
        @Operation(summary = "Crear nueva tarifa de agua", description = "Registra una nueva regla tarifaria (precio por m3 base, cuota fija de red y precio de m3 excedente).", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<TarifaAguaDTO>> crearTarifa(
                        @Valid @RequestBody TarifaAguaDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                TarifaAguaDTO response = aguaService.crearTarifa(requestDTO, tenantId, usuarioId);

                return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                                response,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                "Tarifa de agua creada exitosamente."));
        }

        @PutMapping("/tarifa/{id}")
        @PreAuthorize("hasAuthority('tarifa_agua:update')")
        @Operation(summary = "Modificar tarifa de agua existente", description = "Actualiza los parámetros tarifarios de una regla de agua existente.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<TarifaAguaDTO>> actualizarTarifa(
                        @PathVariable UUID id,
                        @Valid @RequestBody TarifaAguaDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                TarifaAguaDTO response = aguaService.actualizarTarifa(id, requestDTO, tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                "Tarifa de agua actualizada exitosamente."));
        }

        @DeleteMapping("/tarifa/{id}")
        @PreAuthorize("hasAuthority('tarifa_agua:delete')")
        @Operation(summary = "Eliminar o dar de baja una tarifa de agua", description = "Desactiva la regla tarifaria seleccionada para que no sea aplicada a nuevos consumos.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Void>> eliminarTarifa(
                        @PathVariable UUID id,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                aguaService.eliminarTarifa(id, tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                null,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                "Tarifa de agua eliminada/desactivada exitosamente."));
        }

        @GetMapping("/tarifa")
        @PreAuthorize("hasAuthority('tarifa_agua:read')")
        @Operation(summary = "Consultar tarifa de agua activa", description = "Recupera la regla tarifaria vigente del condominio.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<TarifaAguaDTO>> obtenerTarifaActiva(
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                TarifaAguaDTO response = aguaService.obtenerTarifaActiva(tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                CondominioErrorCode.SUCCESS_AGUA.getDefaultMessage()));
        }

        @GetMapping("/tarifas")
        @PreAuthorize("hasAuthority('tarifa_agua:read')")
        @Operation(summary = "Listar todas las tarifas de agua del condominio", description = "Recupera el listado completo de tarifas activas e históricas.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<List<TarifaAguaDTO>>> listarTarifas(
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                List<TarifaAguaDTO> response = aguaService.listarTarifas(tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                "Listado de tarifas obtenido exitosamente."));
        }

        // ========================================================================
        // 2. MACRO-MEDIDOR CENTRAL
        // ========================================================================

        @PostMapping("/macro-medidor")
        @PreAuthorize("hasAuthority('macro_medidor:create')")
        @Operation(summary = "Registrar lectura del macro-medidor central del condominio", description = "Registra la lectura del macro-medidor general, la foto de evidencia y el recibo oficial emitido por el organismo de agua.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<MacroLecturaResponseDTO>> registrarMacroMedidor(
                        @Valid @RequestBody MacroLecturaRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                MacroLecturaResponseDTO response = aguaService.registrarMacroMedidor(requestDTO, tenantId, usuarioId);

                return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                                response,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                "Lectura de macro-medidor registrada exitosamente."));
        }

        @PutMapping("/macro-medidor/{id}")
        @PreAuthorize("hasAuthority('macro_medidor:update')")
        @Operation(summary = "Actualizar lectura de macro-medidor", description = "Permite corregir lecturas, recibos o montos del macro-medidor central y recalcular el balance de fugas.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<MacroLecturaResponseDTO>> actualizarMacroMedidor(
                        @PathVariable UUID id,
                        @Valid @RequestBody MacroLecturaRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                MacroLecturaResponseDTO response = aguaService.actualizarMacroMedidor(id, requestDTO, tenantId,
                                usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                "Lectura de macro-medidor actualizada exitosamente."));
        }

        @DeleteMapping("/macro-medidor/{id}")
        @PreAuthorize("hasAuthority('macro_medidor:delete')")
        @Operation(summary = "Eliminar lectura de macro-medidor", description = "Elimina el registro de macro-medidor del período.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Void>> eliminarMacroMedidor(
                        @PathVariable UUID id,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                aguaService.eliminarMacroMedidor(id, tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                null,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                "Lectura de macro-medidor eliminada exitosamente."));
        }

        @GetMapping("/macro-medidor")
        @PreAuthorize("hasAuthority('macro_medidor:read')")
        @Operation(summary = "Consultar macro-medidor por período (Año/Mes)", description = "Recupera los datos del macro-medidor, consumo y costo promedio por m3 del período.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<MacroLecturaResponseDTO>> obtenerMacroLecturaPeriodo(
                        @RequestParam("anio") Integer anio,
                        @RequestParam("mes") Integer mes,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                MacroLecturaResponseDTO response = aguaService.obtenerMacroLecturaPeriodo(anio, mes, tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                CondominioErrorCode.SUCCESS_AGUA.getDefaultMessage()));
        }

        @GetMapping("/macro-medidor/anterior")
        @PreAuthorize("hasAuthority('macro_medidor:read') or hasAuthority('macro_medidor:create')")
        @Operation(summary = "Consultar lectura anterior sugerida para el macro-medidor", description = "Devuelve la lecturaActualM3 del último macro-medidor previo al período consultado para prellenar automáticamente la captura.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<MacroLecturaAnteriorDTO>> obtenerMacroLecturaAnterior(
                        @RequestParam("anio") Integer anio,
                        @RequestParam("mes") Integer mes,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                MacroLecturaAnteriorDTO response = aguaService.obtenerMacroLecturaAnterior(anio, mes, tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                "Lectura anterior de macro-medidor consultada exitosamente."));
        }

        @GetMapping("/macro-medidor/{id}")
        @PreAuthorize("hasAuthority('macro_medidor:read')")
        @Operation(summary = "Consultar macro-medidor por ID", description = "Recupera los datos de un registro de macro-medidor específico.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<MacroLecturaResponseDTO>> obtenerMacroLecturaPorId(
                        @PathVariable UUID id,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                MacroLecturaResponseDTO response = aguaService.obtenerMacroLecturaPorId(id, tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                CondominioErrorCode.SUCCESS_AGUA.getDefaultMessage()));
        }

        // ========================================================================
        // 3. LECTURAS INDIVIDUALES POR CASA
        // ========================================================================

        @GetMapping("/hoja-captura")
        @PreAuthorize("hasAuthority('lectura_agua:read') or hasAuthority('lectura_general_agua:read') or hasAuthority('lectura_agua:create')")
        @Operation(summary = "Obtener hoja de captura mensual de agua por unidades", description = "Devuelve todas las unidades activas (incluyendo áreas comunes como Caseta) con su lectura anterior sugerida automáticamente del último período previo y el estado actual de captura.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<List<HojaCapturaAguaItemDTO>>> obtenerHojaCapturaPeriodo(
                        @RequestParam("anio") Integer anio,
                        @RequestParam("mes") Integer mes,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                List<HojaCapturaAguaItemDTO> response = aguaService.obtenerHojaCapturaPeriodo(anio, mes, tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                "Hoja de captura de agua obtenida exitosamente."));
        }

        @PostMapping("/lecturas")
        @PreAuthorize("hasAuthority('lectura_agua:create')")
        @Operation(summary = "Registrar lectura individual por casa con generación automática de cargo", description = "Captura la lectura individual con foto de evidencia, calcula el consumo, aplica la tarifa y genera automáticamente la cuenta por cobrar a la casa.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<LecturaAguaResponseDTO>> registrarLecturaIndividual(
                        @Valid @RequestBody LecturaAguaIndividualRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                LecturaAguaResponseDTO response = aguaService.registrarLecturaIndividual(requestDTO, tenantId,
                                usuarioId);

                return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                                response,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                "Lectura de agua registrada y cargo generado exitosamente."));
        }

        @PutMapping("/lecturas/{id}")
        @PreAuthorize("hasAuthority('lectura_agua:update')")
        @Operation(summary = "Actualizar lectura individual de agua", description = "Corrige la lectura, recalcula consumo, actualiza el cargo pendiente (si no ha sido pagado) y ajusta el balance de fugas.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<LecturaAguaResponseDTO>> actualizarLecturaIndividual(
                        @PathVariable UUID id,
                        @Valid @RequestBody LecturaAguaIndividualRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                LecturaAguaResponseDTO response = aguaService.actualizarLecturaIndividual(id, requestDTO, tenantId,
                                usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                "Lectura de agua actualizada exitosamente."));
        }

        @DeleteMapping("/lecturas/{id}")
        @PreAuthorize("hasAuthority('lectura_agua:delete')")
        @Operation(summary = "Eliminar lectura individual de agua", description = "Elimina el registro de lectura y cancela/elimina el cargo pendiente asociado si aún no ha sido pagado.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Void>> eliminarLecturaIndividual(
                        @PathVariable UUID id,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                aguaService.eliminarLecturaIndividual(id, tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                null,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                "Lectura de agua y cargo asociado eliminados exitosamente."));
        }

        @GetMapping("/lecturas/{id}")
        @PreAuthorize("hasAuthority('lectura_general_agua:read') or hasAuthority('lectura_agua:read')")
        @Operation(summary = "Consultar lectura individual por ID", description = "Obtiene los detalles de una lectura individual específica y su cargo asociado.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<LecturaAguaResponseDTO>> obtenerLecturaPorId(
                        @PathVariable UUID id,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                LecturaAguaResponseDTO response = aguaService.obtenerLecturaPorId(id, tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                CondominioErrorCode.SUCCESS_AGUA.getDefaultMessage()));
        }

        @GetMapping("/lecturas/{id}/pdf")
        @PreAuthorize("hasAuthority('lectura_general_agua:read') or hasAuthority('lectura_agua:read')")
        @Operation(summary = "Descargar o previsualizar recibo de agua estilo CEA en PDF", description = "Genera el recibo oficial de servicio medido en PDF con desglose tarifario y gráfica de consumo histórico.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<byte[]> descargarReciboAguaPdf(
                        @PathVariable UUID id,
                        @RequestParam(name = "download", defaultValue = "false") boolean download,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                byte[] pdfBytes = aguaService.generarPdfReciboAgua(id, tenantId);

                String disposition = download ? "attachment" : "inline";
                String filename = "Recibo_Agua_" + id + ".pdf";

                org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
                headers.setContentType(org.springframework.http.MediaType.APPLICATION_PDF);
                headers.setContentDisposition(org.springframework.http.ContentDisposition.builder(disposition)
                                .filename(filename)
                                .build());

                return ResponseEntity.ok()
                                .headers(headers)
                                .body(pdfBytes);
        }

        @GetMapping("/lecturas")
        @PreAuthorize("hasAuthority('lectura_general_agua:read') or hasAuthority('lectura_agua:read')")
        @Operation(summary = "Listar lecturas de agua del período con filtros avanzados y paginación", description = "Consulta el listado de lecturas registradas en un mes y año con búsqueda por vivienda/medidor, filtros por estatus/área común/rangos y ordenamiento por importe, consumo, vivienda o fecha.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<LecturaAguaResponseDTO>>> listarLecturasPeriodo(
                        @RequestParam("anio") Integer anio,
                        @RequestParam("mes") Integer mes,
                        @RequestParam(name = "search", required = false) String search,
                        @RequestParam(name = "estatus", required = false) EstatusLecturaAgua estatus,
                        @RequestParam(name = "esAreaComun", required = false) Boolean esAreaComun,
                        @RequestParam(name = "consumoMin", required = false) BigDecimal consumoMin,
                        @RequestParam(name = "consumoMax", required = false) BigDecimal consumoMax,
                        @RequestParam(name = "montoMin", required = false) BigDecimal montoMin,
                        @RequestParam(name = "montoMax", required = false) BigDecimal montoMax,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @RequestParam(name = "sortBy", defaultValue = FIELD_FECHA_LECTURA) String sortBy,
                        @RequestParam(name = "direction", defaultValue = "DESC") String direction,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);

                Sort.Direction dir = "ASC".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
                String validSort = resolverCampoOrdenamientoLecturas(sortBy);
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(dir, validSort));

                Page<LecturaAguaResponseDTO> response = aguaService.listarLecturasPeriodo(
                                anio, mes, search, estatus, esAreaComun,
                                consumoMin, consumoMax, montoMin, montoMax,
                                tenantId, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                "Listado de lecturas del período recuperado exitosamente."));
        }

        private String resolverCampoOrdenamientoLecturas(String sortBy) {
                if (sortBy == null) {
                        return FIELD_FECHA_LECTURA;
                }
                return switch (sortBy) {
                        case FIELD_CREATED_AT -> FIELD_CREATED_AT;
                        case "montoTotal" -> "montoTotal";
                        case "consumoM3" -> "consumoM3";
                        case "vivienda", "numeroIdentificadorCasa" -> "casa.numeroIdentificador";
                        case "estatus" -> "estatus";
                        default -> FIELD_FECHA_LECTURA;
                };
        }

        @GetMapping("/resumen-periodo")
        @PreAuthorize("hasAuthority('lectura_general_agua:read') or hasAuthority('lectura_agua:read')")
        @Operation(summary = "Consultar resumen de auditoría del período de agua", description = "Devuelve el conteo de casas activas, capturas en borrador, aprobadas, pendientes y si el período está listo para emitir recibos.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<PeriodoAguaResumenDTO>> obtenerResumenPeriodo(
                        @RequestParam("anio") Integer anio,
                        @RequestParam("mes") Integer mes,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                PeriodoAguaResumenDTO response = aguaService.obtenerResumenPeriodo(anio, mes, tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                "Resumen de auditoría de agua recuperado exitosamente."));
        }

        @PostMapping("/recalcular-borradores")
        @PreAuthorize("hasAuthority('lectura_agua:update') or hasAuthority('lectura_agua:approve')")
        @Operation(summary = "Recalcular lecturas en borrador con la tarifa vigente", description = "Recalcula en lote todas las lecturas en estatus BORRADOR de un período aplicando la tarifa activa actual para cuadrar contra el recibo oficial antes de aprobar.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<RecalculoBorradoresAguaResponseDTO>> recalcularBorradoresPeriodo(
                        @Valid @RequestBody RecalculoBorradoresAguaRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                RecalculoBorradoresAguaResponseDTO response = aguaService.recalcularBorradoresPeriodo(requestDTO,
                                tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                "Lecturas en borrador recalculadas exitosamente con la tarifa vigente."));
        }

        @PostMapping("/aprobar-periodo")
        @PreAuthorize("hasAuthority('lectura_agua:approve')")
        @Operation(summary = "Aprobar masivamente lecturas de agua y generar cargos a casas", description = "Flujo de aprobación masiva del administrador: valida que todas las casas tengan lectura capturada, cambia el estatus a APROBADA y emite las cuentas por cobrar correspondientes.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<AprobacionLecturasPeriodoResponseDTO>> aprobarPeriodoLecturas(
                        @Valid @RequestBody AprobacionLecturasPeriodoRequestDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                AprobacionLecturasPeriodoResponseDTO response = aguaService.aprobarPeriodoLecturas(requestDTO, tenantId,
                                usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                "Período de agua aprobado masivamente y cargos emitidos con éxito."));
        }

        // ========================================================================
        // 4. BALANCE DE FUGAS
        // ========================================================================

        @GetMapping("/balance-fugas")
        @PreAuthorize("hasAuthority('balance_fugas:read')")
        @Operation(summary = "Calcular balance de fugas de agua del período", description = "Compara el consumo del macro-medidor central contra la suma de lecturas individuales para detectar fugas ocultas y su costo económico.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<BalanceFugaAguaDTO>> calcularBalanceFugas(
                        @RequestParam("anio") Integer anio,
                        @RequestParam("mes") Integer mes,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                BalanceFugaAguaDTO response = aguaService.calcularBalanceFugas(anio, mes, tenantId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                "Balance de fugas calculado exitosamente."));
        }
}
