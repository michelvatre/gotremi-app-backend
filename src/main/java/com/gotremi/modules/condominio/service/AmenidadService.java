package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.AmenidadDTO;
import com.gotremi.modules.condominio.dto.AprobacionReservaDTO;
import com.gotremi.modules.condominio.dto.ReservaAmenidadRequestDTO;
import com.gotremi.modules.condominio.dto.ReservaAmenidadResponseDTO;
import com.gotremi.modules.condominio.enums.EstatusReserva;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface AmenidadService {

    AmenidadDTO crearAmenidad(AmenidadDTO dto, String tenantId, UUID usuarioId);

    AmenidadDTO actualizarAmenidad(UUID id, AmenidadDTO dto, String tenantId, UUID usuarioId);

    void eliminarAmenidad(UUID id, String tenantId, UUID usuarioId);

    List<AmenidadDTO> listarAmenidadesActivas(String tenantId);

    List<AmenidadDTO> listarAmenidades(Boolean soloActivas, String search, String tenantId);

    Page<AmenidadDTO> listarAmenidadesPaginado(String tenantId, Pageable pageable);

    AmenidadDTO obtenerAmenidadPorId(UUID id, String tenantId);

    ReservaAmenidadResponseDTO solicitarReserva(ReservaAmenidadRequestDTO dto, String tenantId, UUID usuarioId);

    ReservaAmenidadResponseDTO solicitarReserva(ReservaAmenidadRequestDTO dto, String tenantId, UUID usuarioId, boolean esAdmin);

    ReservaAmenidadResponseDTO obtenerReservaPorId(UUID id, String tenantId);

    ReservaAmenidadResponseDTO obtenerReservaPorId(UUID id, String tenantId, UUID usuarioId, boolean esAdmin);

    ReservaAmenidadResponseDTO resolverReserva(UUID id, AprobacionReservaDTO dto, String tenantId, UUID usuarioId);

    ReservaAmenidadResponseDTO cancelarReserva(UUID id, String motivo, String tenantId, UUID usuarioId, boolean puedeGestionarTodo);

    Page<ReservaAmenidadResponseDTO> listarReservasGlobal(
            String search,
            UUID amenidadId,
            UUID casaId,
            EstatusReserva estatus,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String tenantId,
            Pageable pageable);

    Page<ReservaAmenidadResponseDTO> listarReservasPorAmenidad(UUID amenidadId, String tenantId, Pageable pageable);

    Page<ReservaAmenidadResponseDTO> listarReservasPorAmenidad(
            UUID amenidadId,
            EstatusReserva estatus,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String tenantId,
            Pageable pageable);

    Page<ReservaAmenidadResponseDTO> listarReservasPorCasa(UUID casaId, String tenantId, Pageable pageable);

    Page<ReservaAmenidadResponseDTO> listarReservasPorCasa(
            UUID casaId,
            UUID amenidadId,
            EstatusReserva estatus,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String tenantId,
            UUID usuarioId,
            boolean esAdmin,
            Pageable pageable);

    Page<ReservaAmenidadResponseDTO> listarMisReservas(String tenantId, UUID usuarioId, Pageable pageable);

    Page<ReservaAmenidadResponseDTO> listarMisReservas(
            UUID casaId,
            UUID amenidadId,
            EstatusReserva estatus,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String search,
            String tenantId,
            UUID usuarioId,
            Pageable pageable);

    Page<ReservaAmenidadResponseDTO> listarMisReservas(
            UUID casaId,
            UUID amenidadId,
            EstatusReserva estatus,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String search,
            boolean soloPropias,
            String tenantId,
            UUID usuarioId,
            boolean esAdmin,
            Pageable pageable);
}
