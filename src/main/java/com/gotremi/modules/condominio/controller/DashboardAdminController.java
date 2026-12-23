package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.modules.condominio.dto.DashboardAdminDTO;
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

@Slf4j
@RestController
@RequestMapping("/api/v1/condominio/dashboard/admin")
@RequiredArgsConstructor
@Tag(name = "Condominio - Dashboard Administrador", description = "Panel ejecutivo con KPIs globales, saldo real en caja, morosidad, flujo de caja, egresos por categoría, agua y pendientes")
public class DashboardAdminController {

    private final DashboardService dashboardService;

    @GetMapping("/resumen")
    @PreAuthorize("hasAuthority('dashboard_admin:read')")
    @Operation(summary = "Obtener KPIs y métricas analíticas del condominio", description = "Retorna saldo global en caja, cartera vencida, morosidad, flujo de caja mensual, egresos por categoría, top deudores, balance de agua y bandeja de pendientes.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<DashboardAdminDTO>> obtenerDashboardAdmin(
            @RequestParam(name = "anio", required = false) Integer anio,
            @RequestParam(name = "mes", required = false) Integer mes,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        DashboardAdminDTO response = dashboardService.obtenerDashboardAdmin(anio, mes, tenantId);

        return ResponseEntity.ok(ApiResponse.success(
                response,
                CondominioErrorCode.SUCCESS_GENERAL.getCodError(),
                "Dashboard administrativo generado exitosamente."
        ));
    }

    @GetMapping("/estado-cuenta-condominio/pdf")
    @PreAuthorize("hasAuthority('dashboard_admin:read')")
    @Operation(summary = "Descargar o previsualizar Estado de Cuenta Financiero del Condominio (Mensual o Anual)", description = "Si se envía anio y mes genera el reporte mensual; si se omite mes genera el anual consolidado con desglose de cumplimiento por unidad.", security = @SecurityRequirement(name = "BearerAuth"))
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
