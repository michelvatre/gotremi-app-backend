package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.modules.condominio.dto.DashboardResidenteDTO;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.service.DashboardService;
import com.gotremi.modules.condominio.util.TenantSecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/condominio/dashboard/residente")
@RequiredArgsConstructor
@Tag(name = "Condominio - Dashboard Residente", description = "Visión integral 360°, transparencia financiera del condominio, detector de fugas de agua, calendario comunitario y gráficas para el residente")
public class DashboardResidenteController {

    private final DashboardService dashboardService;

    @GetMapping("/mi-casa")
    @PreAuthorize("hasAuthority('dashboard_residente:read')")
    @Operation(summary = "Obtener dashboard principal 360° de la casa y transparencia del condominio", description = "Retorna adeudos, saldo a favor, saldo global del condominio, comparativo anual de agua, alerta de posible fuga, calendario de amenidades, documentos recientes y estado de constancia.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<DashboardResidenteDTO>> obtenerDashboardMiCasa(
            @RequestParam(name = "casaId", required = false) UUID casaId,
            @RequestParam(name = "anio", required = false) Integer anio,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

        DashboardResidenteDTO response = dashboardService.obtenerDashboardResidente(casaId, anio, tenantId, usuarioId);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                CondominioErrorCode.SUCCESS_GENERAL.getCodError(),
                "Dashboard de residente recuperado exitosamente."
        ));
    }

    @GetMapping("/estado-cuenta-condominio/pdf")
    @PreAuthorize("hasAuthority('dashboard_residente:read')")
    @Operation(summary = "Descargar o previsualizar Estado de Cuenta Financiero del Condominio (Transparencia Mensual o Anual)", description = "Permite a cualquier residente descargar el reporte financiero del condominio por mes o anual con cumplimiento por unidad (sin datos personales).", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<byte[]> descargarEstadoCuentaCondominioPdf(
            @RequestParam(name = "anio", required = false) Integer anio,
            @RequestParam(name = "mes", required = false) Integer mes,
            @RequestParam(name = "download", defaultValue = "false") boolean download,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        byte[] pdfBytes = dashboardService.generarPdfEstadoCuentaCondominio(anio, mes, tenantId);

        String periodoSuffix = mes != null ? String.format("%s_%02d", anio != null ? anio : "actual", mes) : String.valueOf(anio != null ? anio : "actual");
        ContentDisposition disposition = (download ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename("Estado_Cuenta_Condominio_" + periodoSuffix + ".pdf", StandardCharsets.UTF_8)
                .build();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(disposition);
        headers.setContentLength(pdfBytes.length);
        headers.add("X-Content-Type-Options", "nosniff");

        return new ResponseEntity<>(pdfBytes, headers, HttpStatus.OK);
    }
}
