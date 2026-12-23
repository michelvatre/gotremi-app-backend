package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.CasaFilterRequest;
import com.gotremi.modules.condominio.dto.CasaRequestDTO;
import com.gotremi.modules.condominio.dto.CasaResponseDTO;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface CasaService {

    CasaResponseDTO crearCasa(CasaRequestDTO requestDTO, String tenantId, UUID usuarioEjecutor);

    CasaResponseDTO actualizarCasa(UUID id, CasaRequestDTO requestDTO, String tenantId, UUID usuarioEjecutor);

    CasaResponseDTO obtenerCasaPorId(UUID id, String tenantId);

    Page<CasaResponseDTO> listarCasasPaginado(String tenantId, CasaFilterRequest filter, Pageable pageable);

    Page<CasaResponseDTO> listarCasasPaginado(String tenantId, EstatusCasa estatus, String filtroTexto, Pageable pageable);

    Page<CasaResponseDTO> listarCasasResidencialesDisponibles(String tenantId, String filtroTexto, Pageable pageable);

    java.util.List<CasaResponseDTO> listarCasasActivasCatalogo(String tenantId);

    void cambiarEstatusCasa(UUID id, EstatusCasa nuevoEstatus, String tenantId, UUID usuarioEjecutor);
}
