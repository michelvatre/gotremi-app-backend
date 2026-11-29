package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.AccesoDispositivoDTO;
import com.gotremi.modules.condominio.dto.AprobacionSolicitudDispositivoDTO;
import com.gotremi.modules.condominio.dto.SolicitudDispositivoRequestDTO;
import com.gotremi.modules.condominio.dto.SolicitudDispositivoResponseDTO;
import com.gotremi.modules.condominio.enums.EstatusDispositivo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface AccesoDispositivoService {

    AccesoDispositivoDTO asignarDispositivo(AccesoDispositivoDTO dto, String tenantId, UUID usuarioId);

    AccesoDispositivoDTO obtenerDispositivoPorId(UUID id, String tenantId);

    AccesoDispositivoDTO actualizarEstatusDispositivo(UUID id, EstatusDispositivo estatus, String tenantId, UUID usuarioId);

    void eliminarDispositivo(UUID id, String tenantId, UUID usuarioId);

    SolicitudDispositivoResponseDTO solicitarDispositivo(SolicitudDispositivoRequestDTO dto, String tenantId, UUID usuarioId);

    SolicitudDispositivoResponseDTO resolverSolicitudDispositivo(UUID id, AprobacionSolicitudDispositivoDTO dto, String tenantId, UUID usuarioId);

    SolicitudDispositivoResponseDTO cancelarSolicitudDispositivo(UUID id, String motivo, String tenantId, UUID usuarioId, boolean puedeGestionarTodo);

    Page<AccesoDispositivoDTO> listarDispositivosPorCasa(UUID casaId, String tenantId, Pageable pageable);

    Page<SolicitudDispositivoResponseDTO> listarSolicitudes(String tenantId, Pageable pageable);

    Page<SolicitudDispositivoResponseDTO> listarMisSolicitudes(String tenantId, UUID usuarioId, Pageable pageable);

    Page<SolicitudDispositivoResponseDTO> listarSolicitudesPorCasa(UUID casaId, String tenantId, Pageable pageable);
}
