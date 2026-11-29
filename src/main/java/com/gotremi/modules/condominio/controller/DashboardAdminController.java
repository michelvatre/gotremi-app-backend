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
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/condominio/dashboard/admin")
@RequiredArgsConstructor
@Tag(name = "Condominio - Dashboard Administrador", description = "Panel ejecutivo con KPIs globales, morosidad, flujo de caja, balance, agua y pendientes")
public class DashboardAdminController {

    private final DashboardService dashboardService;

    @GetMapping("/resumen")
    @PreAuthorize("hasAuthority('dashboard_admin:read') or hasAnyRole('ADMIN', 'SUPER_ADMIN', 'ADMIN_CONDOMINIO')")
    @Operation(summary = "Obtener KPIs y métricas analíticas del condominio", description = "Retorna cartera vencida, morosidad, flujo de caja mensual, top deudores, balance de agua y bandeja de pendientes.", security = @SecurityRequirement(name = "BearerAuth"))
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
}
