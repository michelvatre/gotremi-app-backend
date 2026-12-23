package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.AccesoDispositivoDTO;
import com.gotremi.modules.condominio.dto.AprobacionSolicitudDispositivoDTO;
import com.gotremi.modules.condominio.dto.EntregaSolicitudDispositivoRequestDTO;
import com.gotremi.modules.condominio.dto.SolicitudDispositivoRequestDTO;
import com.gotremi.modules.condominio.dto.SolicitudDispositivoResponseDTO;
import com.gotremi.modules.condominio.enums.EstatusDispositivo;
import com.gotremi.modules.condominio.enums.EstatusSolicitudDispositivo;
import com.gotremi.modules.condominio.enums.TipoDispositivoAcceso;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.UUID;

public interface AccesoDispositivoService {

    AccesoDispositivoDTO asignarDispositivo(AccesoDispositivoDTO dto, String tenantId, UUID usuarioId);

    AccesoDispositivoDTO actualizarDispositivo(UUID id, AccesoDispositivoDTO dto, String tenantId, UUID usuarioId);

    AccesoDispositivoDTO obtenerDispositivoPorId(UUID id, String tenantId);

    AccesoDispositivoDTO obtenerDispositivoPorId(UUID id, String tenantId, UUID usuarioId, boolean esAdmin);

    AccesoDispositivoDTO actualizarEstatusDispositivo(UUID id, EstatusDispositivo estatus, String tenantId, UUID usuarioId);

    void eliminarDispositivo(UUID id, String tenantId, UUID usuarioId);

    Page<AccesoDispositivoDTO> listarDispositivosGlobal(
            String search,
            UUID casaId,
            TipoDispositivoAcceso tipoDispositivo,
            EstatusDispositivo estatus,
            String tenantId,
            Pageable pageable);

    Page<AccesoDispositivoDTO> listarDispositivosPorCasa(UUID casaId, String tenantId, Pageable pageable);

    Page<AccesoDispositivoDTO> listarDispositivosPorCasa(UUID casaId, String tenantId, UUID usuarioId, boolean esAdmin, Pageable pageable);

    Page<AccesoDispositivoDTO> listarDispositivosPorCasa(
            UUID casaId,
            TipoDispositivoAcceso tipoDispositivo,
            EstatusDispositivo estatus,
            String search,
            String tenantId,
            UUID usuarioId,
            boolean esAdmin,
            Pageable pageable);

    SolicitudDispositivoResponseDTO solicitarDispositivo(SolicitudDispositivoRequestDTO dto, String tenantId, UUID usuarioId);

    SolicitudDispositivoResponseDTO solicitarDispositivo(SolicitudDispositivoRequestDTO dto, String tenantId, UUID usuarioId, boolean esAdmin);

    SolicitudDispositivoResponseDTO resolverSolicitudDispositivo(UUID id, AprobacionSolicitudDispositivoDTO dto, String tenantId, UUID usuarioId);

    SolicitudDispositivoResponseDTO entregarSolicitudDispositivo(UUID id, EntregaSolicitudDispositivoRequestDTO dto, String tenantId, UUID usuarioId);

    SolicitudDispositivoResponseDTO cancelarSolicitudDispositivo(UUID id, String motivo, String tenantId, UUID usuarioId, boolean puedeGestionarTodo);

    Page<SolicitudDispositivoResponseDTO> listarSolicitudes(String tenantId, Pageable pageable);

    Page<SolicitudDispositivoResponseDTO> listarSolicitudes(
            String search,
            UUID casaId,
            EstatusSolicitudDispositivo estatus,
            TipoDispositivoAcceso tipoDispositivo,
            String tenantId,
            Pageable pageable);

    Page<SolicitudDispositivoResponseDTO> listarMisSolicitudes(String tenantId, UUID usuarioId, Pageable pageable);

    Page<SolicitudDispositivoResponseDTO> listarMisSolicitudes(
            UUID casaId,
            TipoDispositivoAcceso tipoDispositivo,
            EstatusSolicitudDispositivo estatus,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String search,
            String tenantId,
            UUID usuarioId,
            Pageable pageable);

    Page<SolicitudDispositivoResponseDTO> listarSolicitudesPorCasa(UUID casaId, String tenantId, Pageable pageable);

    Page<SolicitudDispositivoResponseDTO> listarSolicitudesPorCasa(UUID casaId, String tenantId, UUID usuarioId, boolean esAdmin, Pageable pageable);
}
