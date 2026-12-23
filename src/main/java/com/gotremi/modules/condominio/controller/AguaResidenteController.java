package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.core.security.AdminAuthorityEvaluator;
import com.gotremi.core.storage.dto.FileDownloadDTO;
import com.gotremi.modules.condominio.dto.LecturaAguaResponseDTO;
import com.gotremi.modules.condominio.dto.TarifaAguaDTO;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.service.AguaService;
import com.gotremi.modules.condominio.util.TenantSecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/condominio/agua")
@RequiredArgsConstructor
@Tag(name = "Agua Residente", description = "Consulta ciudadana/residente de consumos de agua históricos, recibos y tarifas")
public class AguaResidenteController {

        public static final String FIELD_CREATED_AT = "createdAt";
        public static final String FIELD_FECHA_LECTURA = "fechaLectura";
        public static final String FIELD_PERIODO_MES = "periodoMes";
        public static final String FIELD_PERIODO_ANIO = "periodoAnio";

        private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
                        FIELD_CREATED_AT,
                        FIELD_FECHA_LECTURA,
                        FIELD_PERIODO_MES,
                        FIELD_PERIODO_ANIO);

        private final AguaService aguaService;

        @GetMapping("/mis-lecturas/{casaId}")
        @PreAuthorize("hasAuthority('my_lectura_agua:read')")
        @Operation(summary = "Consultar historial de lecturas de agua aprobadas de la casa", description = "Permite al residente ver sus lecturas aprobadas (filtrables por año y mes para gráficas), fotos de medidor y desglose de consumo con validación anti-IDOR.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<LecturaAguaResponseDTO>>> listarMisLecturas(
                        @PathVariable UUID casaId,
                        @RequestParam(name = "anio", required = false) Integer anio,
                        @RequestParam(name = "mes", required = false) Integer mes,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "12") int size,
                        @RequestParam(name = "sortBy", defaultValue = FIELD_FECHA_LECTURA) String sortBy,
                        @RequestParam(name = "direction", defaultValue = "DESC") String direction,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = AdminAuthorityEvaluator.isAdmin(authentication);

                Sort.Direction dir = "ASC".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
                String validSort = (sortBy != null && ALLOWED_SORT_FIELDS.contains(sortBy))
                                ? sortBy
                                : FIELD_FECHA_LECTURA;
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(dir, validSort));

                Page<LecturaAguaResponseDTO> response = aguaService.listarLecturasResidente(
                                casaId, anio, mes, tenantId, usuarioId, esAdmin, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                "Historial de lecturas de agua recuperado exitosamente."));
        }

        @GetMapping("/mis-lecturas/{lecturaId}/pdf")
        @PreAuthorize("hasAuthority('my_lectura_agua:read')")
        @Operation(summary = "Descargar o previsualizar recibo de agua estilo CEA en PDF (Residente)", description = "Permite al residente descargar su recibo oficial aprobado de agua con gráfica de consumo y desglose (validación anti-BOLA).", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<byte[]> descargarMiReciboAguaPdf(
                        @PathVariable UUID lecturaId,
                        @RequestParam(name = "download", defaultValue = "false") boolean download,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = AdminAuthorityEvaluator.isAdmin(authentication);

                byte[] pdfBytes = aguaService.generarPdfReciboAguaResidente(lecturaId, tenantId, usuarioId, esAdmin);

                String disposition = download ? "attachment" : "inline";
                String filename = "Mi_Recibo_Agua_" + lecturaId + ".pdf";

                org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
                headers.setContentType(org.springframework.http.MediaType.APPLICATION_PDF);
                headers.setContentDisposition(org.springframework.http.ContentDisposition.builder(disposition)
                                .filename(filename)
                                .build());

                return ResponseEntity.ok()
                                .headers(headers)
                                .body(pdfBytes);
        }

        @GetMapping("/mis-lecturas/{lecturaId}/recibo-general")
        @PreAuthorize("hasAuthority('my_lectura_agua:read')")
        @Operation(summary = "Descargar o previsualizar recibo oficial general CEA del macro-medidor (Residente)", description = "Proxy seguro autenticado que descarga el recibo general de la CEA adjunto al macro-medidor del período de la lectura, validando anti-BOLA y estatus APROBADA.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<byte[]> descargarReciboGeneralCea(
                        @PathVariable UUID lecturaId,
                        @RequestParam(name = "inline", defaultValue = "false") boolean inline,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = AdminAuthorityEvaluator.isAdmin(authentication);
                String clientIp = extractClientIp(request);

                FileDownloadDTO archivo = aguaService.descargarReciboGeneralResidente(
                                lecturaId, tenantId, usuarioId, esAdmin, clientIp);
                return construirRespuestaArchivo(archivo, inline);
        }

        @GetMapping("/mis-lecturas/{lecturaId}/foto-macro")
        @PreAuthorize("hasAuthority('my_lectura_agua:read')")
        @Operation(summary = "Descargar o previsualizar fotografía del macro-medidor general del período (Residente)", description = "Proxy seguro autenticado que descarga la evidencia fotográfica del macro-medidor general del período, validando anti-BOLA y estatus APROBADA.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<byte[]> descargarFotoMacroMedidor(
                        @PathVariable UUID lecturaId,
                        @RequestParam(name = "inline", defaultValue = "false") boolean inline,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = AdminAuthorityEvaluator.isAdmin(authentication);
                String clientIp = extractClientIp(request);

                FileDownloadDTO archivo = aguaService.descargarFotoMacroResidente(
                                lecturaId, tenantId, usuarioId, esAdmin, clientIp);
                return construirRespuestaArchivo(archivo, inline);
        }

        private ResponseEntity<byte[]> construirRespuestaArchivo(FileDownloadDTO archivo, boolean inline) {
                MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
                if (archivo.mimeType() != null && !archivo.mimeType().isBlank()) {
                        try {
                                mediaType = MediaType.parseMediaType(archivo.mimeType());
                        } catch (Exception ignored) {
                                mediaType = MediaType.APPLICATION_OCTET_STREAM;
                        }
                }
                String safeFilename = sanitizarFilename(archivo.filename());
                ContentDisposition disposition = (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                                .filename(safeFilename, StandardCharsets.UTF_8)
                                .build();

                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(mediaType);
                headers.setContentDisposition(disposition);
                headers.setContentLength(archivo.sizeBytes());
                headers.add("X-Content-Type-Options", "nosniff");

                return new ResponseEntity<>(archivo.content(), headers, HttpStatus.OK);
        }

        private String extractClientIp(HttpServletRequest request) {
                if (request == null) {
                        return "127.0.0.1";
                }
                String forwarded = request.getHeader("X-Forwarded-For");
                if (forwarded != null && !forwarded.isBlank()) {
                        return forwarded.split(",")[0].trim();
                }
                return request.getRemoteAddr();
        }

        private String sanitizarFilename(String filename) {
                if (filename == null || filename.isBlank()) {
                        return "evidencia_agua.bin";
                }
                return filename.replaceAll("[\\r\\n\"\\\\]", "_");
        }

        @GetMapping("/tarifa")
        @PreAuthorize("hasAuthority('my_tarifa_agua:read')")
        @Operation(summary = "Consultar tarifa de agua vigente (Transparencia para residentes)", description = "Permite a los condóminos conocer los precios por m3 y cuotas aprobadas.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<TarifaAguaDTO>> consultarTarifa(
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
}
