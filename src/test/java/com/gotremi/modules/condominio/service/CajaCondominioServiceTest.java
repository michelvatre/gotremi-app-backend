package com.gotremi.modules.condominio.service;

import com.gotremi.core.storage.service.FileStorageService;
import com.gotremi.modules.condominio.dto.MovimientoCajaRequestDTO;
import com.gotremi.modules.condominio.dto.MovimientoCajaResponseDTO;
import com.gotremi.modules.condominio.dto.ResumenFinancieroCajaDTO;
import com.gotremi.modules.condominio.dto.TraspasoCajaRequestDTO;
import com.gotremi.modules.condominio.entity.MovimientoCajaCondominioEntity;
import com.gotremi.modules.condominio.enums.FondoCaja;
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

    @Mock
    private FileStorageService fileStorageService;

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

        when(cajaRepository.findWithFilters(eq(tenantId), eq(TipoMovimientoCaja.INGRESO), eq(FondoCaja.BANCO), eq("EVENTO"), any(), any(), eq("salón"), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(entity)));

        Page<MovimientoCajaResponseDTO> result = cajaService.listarMovimientos(
                TipoMovimientoCaja.INGRESO,
                FondoCaja.BANCO,
                "EVENTO",
                LocalDate.now().minusDays(7),
                LocalDate.now(),
                "  salón ",
                tenantId,
                pageable
        );

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals("EVENTO", result.getContent().get(0).getCategoria());
    }

    @Test
    @DisplayName("Debe depurar factura PDF/XML anterior en R2 al actualizar un movimiento")
    void testActualizarMovimientoLimpiaFacturaAnteriorR2() {
        UUID movimientoId = UUID.randomUUID();
        String oldPdf = "https://pub-r2.dev/factura-vieja.pdf";
        String newPdf = "https://pub-r2.dev/factura-nueva.pdf";

        MovimientoCajaCondominioEntity entity = MovimientoCajaCondominioEntity.builder()
                .id(movimientoId)
                .tenantId(tenantId)
                .tipoMovimiento(TipoMovimientoCaja.EGRESO)
                .categoria("MANTENIMIENTO")
                .concepto("Servicio eléctrico")
                .monto(BigDecimal.valueOf(1500))
                .facturaPdfUrl(oldPdf)
                .build();

        MovimientoCajaRequestDTO request = MovimientoCajaRequestDTO.builder()
                .tipoMovimiento(TipoMovimientoCaja.EGRESO)
                .categoria("MANTENIMIENTO")
                .concepto("Servicio eléctrico actualizado")
                .monto(BigDecimal.valueOf(1500))
                .facturaPdfUrl(newPdf)
                .build();

        when(cajaRepository.findByTenantIdAndId(tenantId, movimientoId)).thenReturn(Optional.of(entity));
        when(cajaRepository.save(any(MovimientoCajaCondominioEntity.class))).thenAnswer(i -> i.getArgument(0));

        MovimientoCajaResponseDTO response = cajaService.actualizarMovimiento(movimientoId, request, tenantId, usuarioId);

        assertEquals(newPdf, response.getFacturaPdfUrl());
        verify(fileStorageService, times(1)).deleteFileByUrl(eq(oldPdf), eq(true), eq(tenantId), eq(usuarioId.toString()), eq("127.0.0.1"));
    }

    @Test
    @DisplayName("Debe depurar archivos PDF y XML en R2 al eliminar un movimiento manual")
    void testEliminarMovimientoLimpiaFacturasR2() {
        UUID movimientoId = UUID.randomUUID();
        String pdfUrl = "https://pub-r2.dev/egreso-1.pdf";
        String xmlUrl = "https://pub-r2.dev/egreso-1.xml";

        MovimientoCajaCondominioEntity entity = MovimientoCajaCondominioEntity.builder()
                .id(movimientoId)
                .tenantId(tenantId)
                .tipoMovimiento(TipoMovimientoCaja.EGRESO)
                .monto(BigDecimal.valueOf(800))
                .facturaPdfUrl(pdfUrl)
                .facturaXmlUrl(xmlUrl)
                .build();

        when(cajaRepository.findByTenantIdAndId(tenantId, movimientoId)).thenReturn(Optional.of(entity));

        cajaService.eliminarMovimiento(movimientoId, tenantId, usuarioId);

        verify(cajaRepository, times(1)).delete(entity);
        verify(fileStorageService, times(1)).deleteFileByUrl(eq(xmlUrl), eq(true), eq(tenantId), eq(usuarioId.toString()), eq("127.0.0.1"));
        verify(fileStorageService, times(1)).deleteFileByUrl(eq(pdfUrl), eq(true), eq(tenantId), eq(usuarioId.toString()), eq("127.0.0.1"));
    }

    @Test
    @DisplayName("Debe registrar traspaso interno entre BANCO y CAJA_CHICA con dos asientos enlazados esTraspaso=true")
    void testRegistrarTraspasoEntreFondos() {
        when(cajaRepository.sumMontoByTenantIdAndFondoAndTipoMovimiento(tenantId, FondoCaja.BANCO, TipoMovimientoCaja.INGRESO))
                .thenReturn(new BigDecimal("10000.00"));
        when(cajaRepository.sumMontoByTenantIdAndFondoAndTipoMovimiento(tenantId, FondoCaja.BANCO, TipoMovimientoCaja.EGRESO))
                .thenReturn(new BigDecimal("2000.00"));
        when(cajaRepository.save(any(MovimientoCajaCondominioEntity.class))).thenAnswer(i -> {
            MovimientoCajaCondominioEntity m = i.getArgument(0);
            if (m.getId() == null) m.setId(UUID.randomUUID());
            return m;
        });

        TraspasoCajaRequestDTO req = TraspasoCajaRequestDTO.builder()
                .fondoOrigen(FondoCaja.BANCO)
                .fondoDestino(FondoCaja.CAJA_CHICA)
                .monto(new BigDecimal("3000.00"))
                .concepto("Fondeo mensual de caja chica")
                .build();

        List<MovimientoCajaResponseDTO> asientos = cajaService.registrarTraspaso(req, tenantId, usuarioId);

        assertEquals(2, asientos.size());
        assertEquals(TipoMovimientoCaja.EGRESO, asientos.get(0).getTipoMovimiento());
        assertEquals(FondoCaja.BANCO, asientos.get(0).getFondo());
        assertEquals(TipoMovimientoCaja.INGRESO, asientos.get(1).getTipoMovimiento());
        assertEquals(FondoCaja.CAJA_CHICA, asientos.get(1).getFondo());
        assertTrue(asientos.get(0).getEsTraspaso());
        assertTrue(asientos.get(1).getEsTraspaso());
        assertEquals(asientos.get(0).getTraspasoGrupoId(), asientos.get(1).getTraspasoGrupoId());
    }

    @Test
    @DisplayName("Debe rechazar traspaso si el fondo de origen no tiene saldo suficiente")
    void testRegistrarTraspasoSaldoInsuficienteFalla() {
        when(cajaRepository.sumMontoByTenantIdAndFondoAndTipoMovimiento(tenantId, FondoCaja.CAJA_CHICA, TipoMovimientoCaja.INGRESO))
                .thenReturn(new BigDecimal("500.00"));
        when(cajaRepository.sumMontoByTenantIdAndFondoAndTipoMovimiento(tenantId, FondoCaja.CAJA_CHICA, TipoMovimientoCaja.EGRESO))
                .thenReturn(BigDecimal.ZERO);

        TraspasoCajaRequestDTO req = TraspasoCajaRequestDTO.builder()
                .fondoOrigen(FondoCaja.CAJA_CHICA)
                .fondoDestino(FondoCaja.BANCO)
                .monto(new BigDecimal("1000.00"))
                .concepto("Depósito a banco")
                .build();

        CondominioException ex = assertThrows(CondominioException.class, () ->
                cajaService.registrarTraspaso(req, tenantId, usuarioId));
        assertEquals(CondominioErrorCode.ERR_CAJA_SALDO_FONDO_INSUFICIENTE, ex.getErrorCode());
    }

    @Test
    @DisplayName("Debe impedir editar un traspaso interno y eliminar ambos asientos al borrarlo")
    void testTraspasoNoEditableYEliminacionConjunta() {
        UUID grupoId = UUID.randomUUID();
        UUID id1 = UUID.randomUUID();
        MovimientoCajaCondominioEntity salida = MovimientoCajaCondominioEntity.builder()
                .id(id1).tenantId(tenantId).tipoMovimiento(TipoMovimientoCaja.EGRESO)
                .fondo(FondoCaja.BANCO).esTraspaso(true).traspasoGrupoId(grupoId)
                .monto(new BigDecimal("1000.00")).build();
        MovimientoCajaCondominioEntity entrada = MovimientoCajaCondominioEntity.builder()
                .id(UUID.randomUUID()).tenantId(tenantId).tipoMovimiento(TipoMovimientoCaja.INGRESO)
                .fondo(FondoCaja.CAJA_CHICA).esTraspaso(true).traspasoGrupoId(grupoId)
                .monto(new BigDecimal("1000.00")).build();

        when(cajaRepository.findByTenantIdAndId(tenantId, id1)).thenReturn(Optional.of(salida));
        when(cajaRepository.findByTenantIdAndTraspasoGrupoId(tenantId, grupoId)).thenReturn(List.of(salida, entrada));

        CondominioException ex = assertThrows(CondominioException.class, () ->
                cajaService.actualizarMovimiento(id1, MovimientoCajaRequestDTO.builder().monto(new BigDecimal("500")).build(), tenantId, usuarioId));
        assertEquals(CondominioErrorCode.ERR_CAJA_TRASPASO_NO_EDITABLE, ex.getErrorCode());

        cajaService.eliminarMovimiento(id1, tenantId, usuarioId);
        verify(cajaRepository, times(1)).deleteAll(List.of(salida, entrada));
    }

    @Test
    @DisplayName("Debe incluir saldoBanco y saldoCajaChica en obtenerResumenFinanciero")
    void testObtenerResumenFinancieroConFondos() {
        when(cajaRepository.sumMontoByTenantIdAndTipoMovimiento(tenantId, TipoMovimientoCaja.INGRESO))
                .thenReturn(new BigDecimal("15000.00"));
        when(cajaRepository.sumMontoByTenantIdAndTipoMovimiento(tenantId, TipoMovimientoCaja.EGRESO))
                .thenReturn(new BigDecimal("5000.00"));
        when(cajaRepository.countByTenantId(tenantId)).thenReturn(10L);
        when(cajaRepository.sumMontoByTenantIdAndFondoAndTipoMovimiento(tenantId, FondoCaja.BANCO, TipoMovimientoCaja.INGRESO))
                .thenReturn(new BigDecimal("12000.00"));
        when(cajaRepository.sumMontoByTenantIdAndFondoAndTipoMovimiento(tenantId, FondoCaja.BANCO, TipoMovimientoCaja.EGRESO))
                .thenReturn(new BigDecimal("4500.00"));
        when(cajaRepository.sumMontoByTenantIdAndFondoAndTipoMovimiento(tenantId, FondoCaja.CAJA_CHICA, TipoMovimientoCaja.INGRESO))
                .thenReturn(new BigDecimal("3000.00"));
        when(cajaRepository.sumMontoByTenantIdAndFondoAndTipoMovimiento(tenantId, FondoCaja.CAJA_CHICA, TipoMovimientoCaja.EGRESO))
                .thenReturn(new BigDecimal("500.00"));

        ResumenFinancieroCajaDTO resumen = cajaService.obtenerResumenFinanciero(null, null, tenantId);

        assertEquals(0, new BigDecimal("10000.00").compareTo(resumen.getBalanceDisponible()));
        assertEquals(0, new BigDecimal("7500.00").compareTo(resumen.getSaldoBanco()));
        assertEquals(0, new BigDecimal("2500.00").compareTo(resumen.getSaldoCajaChica()));
    }
}
