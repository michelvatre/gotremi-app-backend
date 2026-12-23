package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.DisponibilidadDispositivoDTO;
import com.gotremi.modules.condominio.dto.InventarioDispositivoConfigRequestDTO;
import com.gotremi.modules.condominio.dto.InventarioDispositivoResponseDTO;
import com.gotremi.modules.condominio.dto.InventarioMovimientoRequestDTO;
import com.gotremi.modules.condominio.dto.InventarioMovimientoResponseDTO;
import com.gotremi.modules.condominio.enums.TipoMovimientoInventarioDispositivo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface InventarioDispositivoService {

    List<InventarioDispositivoResponseDTO> listarInventario(String tenantId);

    List<DisponibilidadDispositivoDTO> consultarDisponibilidad(String tenantId);

    InventarioDispositivoResponseDTO configurarInventario(
            UUID conceptoId,
            InventarioDispositivoConfigRequestDTO dto,
            String tenantId,
            UUID usuarioId);

    InventarioDispositivoResponseDTO registrarMovimientoManual(
            UUID conceptoId,
            InventarioMovimientoRequestDTO dto,
            String tenantId,
            UUID usuarioId);

    Page<InventarioMovimientoResponseDTO> listarMovimientos(
            UUID conceptoId,
            TipoMovimientoInventarioDispositivo tipoMovimiento,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String tenantId,
            Pageable pageable);

    void reservarStockPorSolicitud(
            String tenantId,
            UUID conceptoId,
            int cantidad,
            UUID solicitudId,
            UUID usuarioId);

    void consumirReservaPorEntrega(
            String tenantId,
            UUID conceptoId,
            int cantidad,
            UUID solicitudId,
            UUID usuarioId);

    void liberarReservaPorCancelacion(
            String tenantId,
            UUID conceptoId,
            int cantidad,
            UUID solicitudId,
            UUID usuarioId,
            String motivo);

    void descontarPorAsignacionDirecta(
            String tenantId,
            UUID conceptoId,
            UUID dispositivoId,
            UUID usuarioId);
}
