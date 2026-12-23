package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.DashboardAdminDTO;
import com.gotremi.modules.condominio.dto.DashboardResidenteDTO;

import java.util.UUID;

public interface DashboardService {

    DashboardResidenteDTO obtenerDashboardResidente(UUID casaId, Integer anio, String tenantId, UUID usuarioId);

    DashboardAdminDTO obtenerDashboardAdmin(Integer anio, Integer mes, String tenantId);

    byte[] generarPdfEstadoCuentaCondominio(Integer anio, Integer mes, String tenantId);
}
