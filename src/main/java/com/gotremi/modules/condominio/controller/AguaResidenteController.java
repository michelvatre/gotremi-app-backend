package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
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
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/condominio/agua")
@RequiredArgsConstructor
@Tag(name = "Agua Residente", description = "Consulta ciudadana/residente de consumos de agua históricos, recibos y tarifas")
public class AguaResidenteController {

        public static final String FIELD_CREATED_AT = "createdAt";
        public static final String FIELD_FECHA_LECTURA = "fechaLectura";

        private final AguaService aguaService;

        @GetMapping("/mis-lecturas/{casaId}")
        @PreAuthorize("hasAuthority('my_lectura_agua:read')")
        @Operation(summary = "Consultar historial de lecturas de agua de la casa", description = "Permite al residente ver sus lecturas mensuales, fotos de medidor y desglose de consumo.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<LecturaAguaResponseDTO>>> listarMisLecturas(
                        @PathVariable UUID casaId,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "12") int size,
                        @RequestParam(name = "sortBy", defaultValue = FIELD_FECHA_LECTURA) String sortBy,
                        @RequestParam(name = "direction", defaultValue = "DESC") String direction,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);

                Sort.Direction dir = "ASC".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
                String validSort = (FIELD_CREATED_AT.equals(sortBy) || FIELD_FECHA_LECTURA.equals(sortBy)) ? sortBy
                                : FIELD_FECHA_LECTURA;
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(dir, validSort));

                Page<LecturaAguaResponseDTO> response = aguaService.listarLecturasPorCasa(casaId, tenantId, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_AGUA.getCodError(),
                                "Historial de lecturas de agua recuperado exitosamente."));
        }

        @GetMapping("/mis-lecturas/{lecturaId}/pdf")
        @PreAuthorize("hasAuthority('my_lectura_agua:read')")
        @Operation(summary = "Descargar o previsualizar recibo de agua estilo CEA en PDF (Residente)", description = "Permite al residente descargar su recibo oficial de agua con gráfica de consumo y desglose.", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<byte[]> descargarMiReciboAguaPdf(
                        @PathVariable UUID lecturaId,
                        @RequestParam(name = "download", defaultValue = "false") boolean download,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                byte[] pdfBytes = aguaService.generarPdfReciboAgua(lecturaId, tenantId);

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
