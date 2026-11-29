package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.ReglaMorosidadRequestDTO;
import com.gotremi.modules.condominio.dto.ReglaMorosidadResponseDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface MorosidadService {

    ReglaMorosidadResponseDTO guardarRegla(ReglaMorosidadRequestDTO requestDTO, String tenantId, UUID usuarioEjecutor);

    ReglaMorosidadResponseDTO obtenerRegla(UUID casaId, String tenantId);

    ReglaMorosidadResponseDTO obtenerReglaPorId(UUID reglaId, String tenantId);

    ReglaMorosidadResponseDTO actualizarRegla(UUID reglaId, ReglaMorosidadRequestDTO requestDTO, String tenantId, UUID usuarioEjecutor);

    void eliminarRegla(UUID reglaId, String tenantId, UUID usuarioEjecutor);

    Page<ReglaMorosidadResponseDTO> listarReglas(String tenantId, Pageable pageable);

    int aplicarRecargosMorosidad(String tenantId, UUID usuarioEjecutor);

    default int aplicarRecargosMorosidadGlobal() {
        return aplicarRecargosMorosidad(null, null);
    }

    void condonarRecargo(UUID cargoId, String motivo, String tenantId, UUID usuarioEjecutor);
}

