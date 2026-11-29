package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.MovimientoCajaRequestDTO;
import com.gotremi.modules.condominio.dto.MovimientoCajaResponseDTO;
import com.gotremi.modules.condominio.dto.ResumenFinancieroCajaDTO;
import com.gotremi.modules.condominio.enums.TipoMovimientoCaja;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.UUID;

public interface CajaCondominioService {

    MovimientoCajaResponseDTO registrarMovimiento(MovimientoCajaRequestDTO request, String tenantId, UUID usuarioId);

    MovimientoCajaResponseDTO actualizarMovimiento(UUID id, MovimientoCajaRequestDTO request, String tenantId, UUID usuarioId);

    void eliminarMovimiento(UUID id, String tenantId, UUID usuarioId);

    Page<MovimientoCajaResponseDTO> listarMovimientos(TipoMovimientoCaja tipo, String categoria, LocalDate fechaInicio, LocalDate fechaFin, String tenantId, Pageable pageable);

    MovimientoCajaResponseDTO obtenerMovimientoPorId(UUID id, String tenantId);

    ResumenFinancieroCajaDTO obtenerResumenFinanciero(LocalDate fechaInicio, LocalDate fechaFin, String tenantId);
}
