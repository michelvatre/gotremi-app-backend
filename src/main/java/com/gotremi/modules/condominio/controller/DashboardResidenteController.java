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
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/condominio/dashboard/residente")
@RequiredArgsConstructor
@Tag(name = "Condominio - Dashboard Residente", description = "Visión integral 360°, finanzas, consumo de agua, pagos y gráficas para el residente")
public class DashboardResidenteController {

    private final DashboardService dashboardService;

    @GetMapping("/mi-casa")
    @PreAuthorize("hasAuthority('dashboard_residente:read') or hasAuthority('residente:read') or hasAnyRole('ADMIN', 'SUPER_ADMIN', 'ADMIN_CONDOMINIO', 'RESIDENTE')")
    @Operation(summary = "Obtener dashboard principal 360° de la casa", description = "Retorna adeudos, saldo a favor, habitantes, tags, series de tiempo para gráficas de pagos y agua.", security = @SecurityRequirement(name = "BearerAuth"))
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
}
