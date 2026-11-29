package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.EstadoCuentaCasaDTO;
import com.gotremi.modules.condominio.dto.SaldoAbonoRequestDTO;
import com.gotremi.modules.condominio.dto.SaldoAjusteManualRequestDTO;
import com.gotremi.modules.condominio.dto.SaldoDevolucionRequestDTO;
import com.gotremi.modules.condominio.dto.SaldoMovimientoResponseDTO;
import com.gotremi.modules.condominio.dto.SaldoReversaRequestDTO;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.enums.TipoMovimientoSaldo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.UUID;

public interface SaldoCasaService {

    SaldoMovimientoResponseDTO abonarSaldoAFavor(SaldoAbonoRequestDTO requestDTO, String tenantId, UUID usuarioEjecutor);

    SaldoMovimientoResponseDTO reversarAbono(UUID abonoId, SaldoReversaRequestDTO requestDTO, String tenantId, UUID usuarioEjecutor);

    SaldoMovimientoResponseDTO devolverSaldoAFavor(SaldoDevolucionRequestDTO requestDTO, String tenantId, UUID usuarioEjecutor);

    SaldoMovimientoResponseDTO ajustarSaldoManual(SaldoAjusteManualRequestDTO requestDTO, String tenantId, UUID usuarioEjecutor);

    Page<SaldoMovimientoResponseDTO> listarMovimientosPorCasa(UUID casaId, String tenantId, TipoMovimientoSaldo tipoMovimiento, Pageable pageable);

    default Page<SaldoMovimientoResponseDTO> listarMovimientosPorCasa(
            UUID casaId,
            String tenantId,
            TipoMovimientoSaldo tipoMovimiento,
            String search,
            LocalDate fechaInicio,
            LocalDate fechaFin,
            Pageable pageable
    ) {
        return listarMovimientosPorCasa(casaId, tenantId, tipoMovimiento, pageable);
    }

    default Page<SaldoMovimientoResponseDTO> listarMisMovimientosSaldo(
            UUID casaId,
            String tenantId,
            UUID usuarioId,
            TipoMovimientoSaldo tipoMovimiento,
            String search,
            LocalDate fechaInicio,
            LocalDate fechaFin,
            Pageable pageable
    ) {
        return Page.empty(pageable);
    }

    EstadoCuentaCasaDTO consultarEstadoCuentaCasa(UUID casaId, String tenantId);

    default EstadoCuentaCasaDTO consultarEstadoCuentaCasa(
            UUID casaId,
            String tenantId,
            String searchCargo,
            TipoCargo tipoCargo,
            EstatusCargo estatusCargo,
            Integer anio,
            Integer mes,
            int cargosPage,
            int cargosSize,
            TipoMovimientoSaldo tipoMovimiento,
            String searchMovimiento,
            LocalDate fechaInicioMov,
            LocalDate fechaFinMov,
            int movimientosPage,
            int movimientosSize
    ) {
        return consultarEstadoCuentaCasa(casaId, tenantId);
    }

    EstadoCuentaCasaDTO consultarMiEstadoCuenta(UUID casaId, String tenantId, UUID usuarioId);

    default EstadoCuentaCasaDTO consultarMiEstadoCuenta(
            UUID casaId,
            String tenantId,
            UUID usuarioId,
            String searchCargo,
            TipoCargo tipoCargo,
            EstatusCargo estatusCargo,
            Integer anio,
            Integer mes,
            int cargosPage,
            int cargosSize,
            TipoMovimientoSaldo tipoMovimiento,
            String searchMovimiento,
            LocalDate fechaInicioMov,
            LocalDate fechaFinMov,
            int movimientosPage,
            int movimientosSize
    ) {
        return consultarMiEstadoCuenta(casaId, tenantId, usuarioId);
    }

    default EstadoCuentaCasaDTO consultarMiEstadoCuenta(String tenantId, UUID usuarioId) {
        return consultarMiEstadoCuenta(null, tenantId, usuarioId);
    }

    byte[] generarPdfEstadoCuentaCasa(UUID casaId, String tenantId, Integer anio, Integer mes);

    byte[] generarPdfMiEstadoCuenta(UUID casaId, String tenantId, UUID usuarioId, Integer anio, Integer mes);

    default byte[] generarPdfMiEstadoCuenta(String tenantId, UUID usuarioId, Integer anio, Integer mes) {
        return generarPdfMiEstadoCuenta(null, tenantId, usuarioId, anio, mes);
    }
}
