package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.MovimientoCajaRequestDTO;
import com.gotremi.modules.condominio.dto.MovimientoCajaResponseDTO;
import com.gotremi.modules.condominio.dto.ResumenFinancieroCajaDTO;
import com.gotremi.modules.condominio.entity.MovimientoCajaCondominioEntity;
import com.gotremi.modules.condominio.enums.TipoMovimientoCaja;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.MovimientoCajaCondominioRepository;
import com.gotremi.modules.condominio.service.impl.CajaCondominioServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CajaCondominioServiceTest {

    @Mock
    private MovimientoCajaCondominioRepository cajaRepository;

    @InjectMocks
    private CajaCondominioServiceImpl cajaService;

    private final String tenantId = "tenant-condo-1";
    private final UUID usuarioId = UUID.randomUUID();

    @Test
    @DisplayName("Debe registrar un egreso operativo con proveedor y factura exitosamente")
    void testRegistrarEgreso() {
        MovimientoCajaRequestDTO request = MovimientoCajaRequestDTO.builder()
                .tipoMovimiento(TipoMovimientoCaja.EGRESO)
                .categoria("MANTENIMIENTO_JARDINERIA")
                .concepto("Poda y fertilización de áreas verdes")
                .monto(BigDecimal.valueOf(3500))
                .proveedorNombre("Jardinería Los Sauces S.A.")
                .facturaFolio("FAC-2026-9912")
                .build();

        when(cajaRepository.save(any(MovimientoCajaCondominioEntity.class))).thenAnswer(invocation -> {
            MovimientoCajaCondominioEntity entity = invocation.getArgument(0);
            entity.setId(UUID.randomUUID());
            entity.setCreatedAt(OffsetDateTime.now());
            return entity;
        });

        MovimientoCajaResponseDTO response = cajaService.registrarMovimiento(request, tenantId, usuarioId);

        assertNotNull(response);
        assertEquals(TipoMovimientoCaja.EGRESO, response.getTipoMovimiento());
        assertEquals(BigDecimal.valueOf(3500), response.getMonto());
        assertEquals("MANTENIMIENTO_JARDINERIA", response.getCategoria());
        assertEquals("Jardinería Los Sauces S.A.", response.getProveedorNombre());
        verify(cajaRepository, times(1)).save(any(MovimientoCajaCondominioEntity.class));
    }

    @Test
    @DisplayName("Debe actualizar un movimiento existente")
    void testActualizarMovimiento() {
        UUID movimientoId = UUID.randomUUID();
        MovimientoCajaCondominioEntity entity = MovimientoCajaCondominioEntity.builder()
                .id(movimientoId)
                .tenantId(tenantId)
                .tipoMovimiento(TipoMovimientoCaja.EGRESO)
                .categoria("MANTENIMIENTO")
                .concepto("Reparación bomba")
                .monto(BigDecimal.valueOf(1000))
                .build();

        MovimientoCajaRequestDTO request = MovimientoCajaRequestDTO.builder()
                .tipoMovimiento(TipoMovimientoCaja.EGRESO)
                .categoria("MANTENIMIENTO_AGUA")
                .concepto("Reparación bomba de agua presurizada")
                .monto(BigDecimal.valueOf(1200))
                .build();

        when(cajaRepository.findByTenantIdAndId(tenantId, movimientoId)).thenReturn(Optional.of(entity));
        when(cajaRepository.save(any(MovimientoCajaCondominioEntity.class))).thenAnswer(i -> i.getArgument(0));

        MovimientoCajaResponseDTO response = cajaService.actualizarMovimiento(movimientoId, request, tenantId, usuarioId);

        assertNotNull(response);
        assertEquals(BigDecimal.valueOf(1200), response.getMonto());
        assertEquals("MANTENIMIENTO_AGUA", response.getCategoria());
        verify(cajaRepository, times(1)).save(entity);
    }

    @Test
    @DisplayName("Debe impedir modificar monto o tipo de un movimiento generado por pago automático")
    void testActualizarMovimientoPagoVinculadoFalla() {
        UUID movimientoId = UUID.randomUUID();
        MovimientoCajaCondominioEntity entity = MovimientoCajaCondominioEntity.builder()
                .id(movimientoId)
                .tenantId(tenantId)
                .tipoMovimiento(TipoMovimientoCaja.INGRESO)
                .categoria("CUOTA_MANTENIMIENTO")
                .concepto("Pago cuota casa 101")
                .monto(BigDecimal.valueOf(1500))
                .pagoId(UUID.randomUUID()) // Vinculado a un pago
                .build();

        MovimientoCajaRequestDTO request = MovimientoCajaRequestDTO.builder()
                .tipoMovimiento(TipoMovimientoCaja.INGRESO)
                .monto(BigDecimal.valueOf(2000)) // Intento de alterar monto
                .build();

        when(cajaRepository.findByTenantIdAndId(tenantId, movimientoId)).thenReturn(Optional.of(entity));

        CondominioException ex = assertThrows(CondominioException.class, () ->
                cajaService.actualizarMovimiento(movimientoId, request, tenantId, usuarioId)
        );
        assertEquals(CondominioErrorCode.ERR_CAJA_PAGO_VINCULADO, ex.getErrorCode());
    }

    @Test
    @DisplayName("Debe eliminar un movimiento de caja manual")
    void testEliminarMovimientoExitoso() {
        UUID movimientoId = UUID.randomUUID();
        MovimientoCajaCondominioEntity entity = MovimientoCajaCondominioEntity.builder()
                .id(movimientoId)
                .tenantId(tenantId)
                .tipoMovimiento(TipoMovimientoCaja.EGRESO)
                .monto(BigDecimal.valueOf(500))
                .build();

        when(cajaRepository.findByTenantIdAndId(tenantId, movimientoId)).thenReturn(Optional.of(entity));

        cajaService.eliminarMovimiento(movimientoId, tenantId, usuarioId);

        verify(cajaRepository, times(1)).delete(entity);
    }

    @Test
    @DisplayName("Debe calcular el resumen financiero general y por rango de fechas")
    void testObtenerResumenFinancieroConFechas() {
        LocalDate desde = LocalDate.now().minusDays(30);
        LocalDate hasta = LocalDate.now();

        when(cajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(eq(tenantId), eq(TipoMovimientoCaja.INGRESO), any(), any()))
                .thenReturn(BigDecimal.valueOf(50000));
        when(cajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(eq(tenantId), eq(TipoMovimientoCaja.EGRESO), any(), any()))
                .thenReturn(BigDecimal.valueOf(18000));
        when(cajaRepository.countByTenantIdAndFechas(eq(tenantId), any(), any())).thenReturn(25L);

        ResumenFinancieroCajaDTO resumen = cajaService.obtenerResumenFinanciero(desde, hasta, tenantId);

        assertNotNull(resumen);
        assertEquals(BigDecimal.valueOf(50000), resumen.getTotalIngresos());
        assertEquals(BigDecimal.valueOf(18000), resumen.getTotalEgresos());
        assertEquals(BigDecimal.valueOf(32000), resumen.getBalanceDisponible());
        assertEquals(25L, resumen.getTotalMovimientos());
        assertEquals(desde, resumen.getFechaInicio());
        assertEquals(hasta, resumen.getFechaFin());
    }

    @Test
    @DisplayName("Debe listar movimientos con filtros")
    void testListarMovimientosConFiltros() {
        Pageable pageable = PageRequest.of(0, 10);
        MovimientoCajaCondominioEntity entity = MovimientoCajaCondominioEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .tipoMovimiento(TipoMovimientoCaja.INGRESO)
                .categoria("EVENTO")
                .concepto("Cobro salón")
                .monto(BigDecimal.valueOf(3000))
                .build();

        when(cajaRepository.findWithFilters(eq(tenantId), eq(TipoMovimientoCaja.INGRESO), eq("EVENTO"), any(), any(), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(entity)));

        Page<MovimientoCajaResponseDTO> result = cajaService.listarMovimientos(
                TipoMovimientoCaja.INGRESO,
                "EVENTO",
                LocalDate.now().minusDays(7),
                LocalDate.now(),
                tenantId,
                pageable
        );

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("EVENTO", result.getContent().get(0).getCategoria());
    }
}
