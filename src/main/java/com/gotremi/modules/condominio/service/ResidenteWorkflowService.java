package com.gotremi.modules.condominio.service;

import com.gotremi.core.storage.dto.FileDownloadDTO;
import com.gotremi.modules.condominio.dto.AprobacionResidenteRequestDTO;
import com.gotremi.modules.condominio.dto.SolicitudResidenteRequestDTO;
import com.gotremi.modules.condominio.dto.UsuarioCasaActualizacionRequestDTO;
import com.gotremi.modules.condominio.dto.UsuarioCasaResponseDTO;
import com.gotremi.modules.condominio.enums.EstatusAprobacion;
import com.gotremi.modules.condominio.enums.TipoRelacionUsuario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.UUID;

public interface ResidenteWorkflowService {

    UsuarioCasaResponseDTO solicitarVinculacion(SolicitudResidenteRequestDTO requestDTO, String tenantId, UUID usuarioId);

    UsuarioCasaResponseDTO obtenerSolicitudPorId(UUID solicitudId, String tenantId);

    UsuarioCasaResponseDTO resolverSolicitud(UUID solicitudId, AprobacionResidenteRequestDTO requestDTO, String tenantId, UUID usuarioAprobador, boolean esAdmin);

    UsuarioCasaResponseDTO cancelarSolicitud(UUID solicitudId, String tenantId, UUID usuarioId, boolean esAdmin);

    UsuarioCasaResponseDTO actualizarVinculacion(UUID vinculacionId, UsuarioCasaActualizacionRequestDTO requestDTO, String tenantId, UUID usuarioEjecutor, boolean esAdmin);

    Page<UsuarioCasaResponseDTO> listarSolicitudesPendientes(String tenantId, Pageable pageable);

    default Page<UsuarioCasaResponseDTO> listarSolicitudesPendientes(
            String tenantId,
            UUID casaId,
            String vivienda,
            String solicitante,
            String contacto,
            EstatusAprobacion estatus,
            TipoRelacionUsuario tipoRelacion,
            LocalDate fechaInicio,
            LocalDate fechaFin,
            String search,
            Pageable pageable
    ) {
        return listarSolicitudesPendientes(tenantId, pageable);
    }

    default Page<UsuarioCasaResponseDTO> listarSolicitudesPendientes(
            String tenantId,
            UUID usuarioConsultante,
            boolean esAdmin,
            UUID casaId,
            String vivienda,
            String solicitante,
            String contacto,
            EstatusAprobacion estatus,
            TipoRelacionUsuario tipoRelacion,
            LocalDate fechaInicio,
            LocalDate fechaFin,
            String search,
            Pageable pageable
    ) {
        return listarSolicitudesPendientes(
                tenantId, casaId, vivienda, solicitante, contacto, estatus, tipoRelacion, fechaInicio, fechaFin, search, pageable
        );
    }

    Page<UsuarioCasaResponseDTO> listarResidentesPorCasa(UUID casaId, EstatusAprobacion estatus, String tenantId, UUID usuarioConsultante, boolean esAdmin, Pageable pageable);

    Page<UsuarioCasaResponseDTO> listarMisCasas(String tenantId, UUID usuarioId, Pageable pageable);

    UsuarioCasaResponseDTO marcarCasaFavorita(UUID vinculacionId, String tenantId, UUID usuarioId);

    void revocarAccesoResidente(UUID vinculacionId, String tenantId, UUID usuarioEjecutor, boolean esAdmin);

    FileDownloadDTO descargarDocumentoAcreditacion(UUID vinculacionId, String tenantId, UUID usuarioConsultante, boolean esAdmin, String clientIp);
}

