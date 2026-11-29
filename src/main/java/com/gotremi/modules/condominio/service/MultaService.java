package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.MultaActualizacionRequestDTO;
import com.gotremi.modules.condominio.dto.MultaCancelacionRequestDTO;
import com.gotremi.modules.condominio.dto.MultaRequestDTO;
import com.gotremi.modules.condominio.dto.MultaResponseDTO;
import com.gotremi.modules.condominio.enums.EstatusMulta;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface MultaService {

    MultaResponseDTO emitirMulta(MultaRequestDTO dto, String tenantId, UUID usuarioId);

    MultaResponseDTO actualizarMulta(UUID id, MultaActualizacionRequestDTO dto, String tenantId, UUID usuarioId);

    MultaResponseDTO cancelarMulta(UUID id, MultaCancelacionRequestDTO dto, String tenantId, UUID usuarioId);

    void eliminarMulta(UUID id, String tenantId, UUID usuarioId);

    MultaResponseDTO obtenerMultaPorId(UUID id, String tenantId);

    Page<MultaResponseDTO> listarMultas(UUID casaId, EstatusMulta estatus, String categoriaMulta, String tenantId, Pageable pageable);

    Page<MultaResponseDTO> listarMultasPorCasa(UUID casaId, String tenantId, Pageable pageable);

    Page<MultaResponseDTO> listarMisMultas(String tenantId, UUID usuarioId, Pageable pageable);
}
