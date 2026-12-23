package com.gotremi.modules.condominio.service;

import com.gotremi.core.pdf.dto.TenantBrandingDTO;
import com.gotremi.core.pdf.service.PdfGeneratorService;
import com.gotremi.core.pdf.service.TenantBrandingService;
import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.entity.*;
import com.gotremi.modules.condominio.enums.*;
import com.gotremi.modules.condominio.repository.*;
import com.gotremi.modules.condominio.service.impl.DashboardServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private CasaRepository casaRepository;
    @Mock
    private UsuarioCasaRepository usuarioCasaRepository;
    @Mock
    private CargoCasaRepository cargoCasaRepository;
    @Mock
    private PagoRepository pagoRepository;
    @Mock
    private LecturaAguaRepository lecturaAguaRepository;
    @Mock
    private MacroMedidorLecturaRepository macroMedidorLecturaRepository;
    @Mock
    private MovimientoCajaCondominioRepository movimientoCajaRepository;
    @Mock
    private SolicitudDispositivoRepository solicitudDispositivoRepository;
    @Mock
    private AccesoDispositivoRepository accesoDispositivoRepository;
    @Mock
    private ReservaAmenidadRepository reservaAmenidadRepository;
    @Mock
    private MultaRepository multaRepository;
    @Mock
    private MorosidadService morosidadService;
    @Mock
    private InventarioDispositivoRepository inventarioDispositivoRepository;
    @Mock
    private ConstanciaNoAdeudoRepository constanciaNoAdeudoRepository;
    @Mock
    private DocumentoCondominioRepository documentoCondominioRepository;
    @Mock
    private PdfGeneratorService pdfGeneratorService;
    @Mock
    private TenantBrandingService tenantBrandingService;

    @InjectMocks
    private DashboardServiceImpl dashboardService;

    private final String tenantId = "tenant-condo-demo";
    private final UUID usuarioId = UUID.randomUUID();
    private CasaEntity casaEntity;
    private CasaEntity casetaEntity;

    @BeforeEach
    void setUp() {
        casaEntity = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .numeroIdentificador("Casa 41")
                .tipoUnidad(TipoUnidad.CASA)
                .esAreaComun(false)
                .saldoAFavor(new BigDecimal("200.00"))
                .totalAdeudo(BigDecimal.ZERO)
                .estatus(EstatusCasa.ACTIVA)
                .build();

        casetaEntity = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .numeroIdentificador("Caseta")
                .tipoUnidad(TipoUnidad.OTRO)
                .esAreaComun(true)
                .estatus(EstatusCasa.ACTIVA)
                .build();
    }

    @Test
    @DisplayName("Dashboard Residente 360: transparencia financiera, agua comparativa 2 años, detector de fuga y calendario")
    void testObtenerDashboardResidenteCompleto() {
        UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .usuarioId(usuarioId)
                .casa(casaEntity)
                .tipoRelacion(TipoRelacionUsuario.PROPIETARIO)
                .estatusAprobacion(EstatusAprobacion.APROBADO_ADMIN)
                .build();

        when(usuarioCasaRepository.findByTenantIdAndUsuarioId(eq(tenantId), eq(usuarioId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(vinculacion)));
        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId()))
                .thenReturn(Optional.of(casaEntity));
        when(cargoCasaRepository.sumMontoPendientePorCasa(eq(tenantId), eq(casaEntity.getId()), any()))
                .thenReturn(BigDecimal.ZERO);

        ReglaMorosidadResponseDTO reglaMock = new ReglaMorosidadResponseDTO(
                UUID.randomUUID(), tenantId, null, "GLOBAL",
                new BigDecimal("5.00"), BigDecimal.ZERO, 10, "PORCENTAJE_SALDO", true, null, true, OffsetDateTime.now());
        when(morosidadService.obtenerRegla(casaEntity.getId(), tenantId)).thenReturn(reglaMock);
        when(cargoCasaRepository.findCargosPendientesPorCasaOrdenados(eq(tenantId), eq(casaEntity.getId()), any()))
                .thenReturn(Collections.emptyList());

        when(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimiento(tenantId, TipoMovimientoCaja.INGRESO))
                .thenReturn(new BigDecimal("180000.00"));
        when(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimiento(tenantId, TipoMovimientoCaja.EGRESO))
                .thenReturn(new BigDecimal("55000.00"));
        when(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(eq(tenantId), eq(TipoMovimientoCaja.INGRESO), any(), any()))
                .thenReturn(new BigDecimal("22000.00"));
        when(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(eq(tenantId), eq(TipoMovimientoCaja.EGRESO), any(), any()))
                .thenReturn(new BigDecimal("12000.00"));
        when(movimientoCajaRepository.sumMontoByTenantIdAndFondoAndTipoMovimiento(tenantId, FondoCaja.BANCO, TipoMovimientoCaja.INGRESO))
                .thenReturn(new BigDecimal("175000.00"));
        when(movimientoCajaRepository.sumMontoByTenantIdAndFondoAndTipoMovimiento(tenantId, FondoCaja.BANCO, TipoMovimientoCaja.EGRESO))
                .thenReturn(new BigDecimal("54000.00"));
        when(movimientoCajaRepository.sumMontoByTenantIdAndFondoAndTipoMovimiento(tenantId, FondoCaja.CAJA_CHICA, TipoMovimientoCaja.INGRESO))
                .thenReturn(new BigDecimal("5000.00"));
        when(movimientoCajaRepository.sumMontoByTenantIdAndFondoAndTipoMovimiento(tenantId, FondoCaja.CAJA_CHICA, TipoMovimientoCaja.EGRESO))
                .thenReturn(new BigDecimal("1000.00"));

        // Lecturas aprobadas: promedio previo ~10 m3, último mes 22 m3 (+120%, delta +12 m3) -> POSIBLE_FUGA
        LecturaAguaEntity dic2026 = LecturaAguaEntity.builder()
                .periodoAnio(2026).periodoMes(12).consumoM3(new BigDecimal("22.00")).montoTotal(new BigDecimal("810.00"))
                .estatus(EstatusLecturaAgua.APROBADA).build();
        LecturaAguaEntity nov2026 = LecturaAguaEntity.builder()
                .periodoAnio(2026).periodoMes(11).consumoM3(new BigDecimal("10.00")).montoTotal(new BigDecimal("350.00"))
                .estatus(EstatusLecturaAgua.APROBADA).build();
        LecturaAguaEntity oct2026 = LecturaAguaEntity.builder()
                .periodoAnio(2026).periodoMes(10).consumoM3(new BigDecimal("10.00")).montoTotal(new BigDecimal("350.00"))
                .estatus(EstatusLecturaAgua.APROBADA).build();
        LecturaAguaEntity nov2025 = LecturaAguaEntity.builder()
                .periodoAnio(2025).periodoMes(11).consumoM3(new BigDecimal("8.50")).montoTotal(new BigDecimal("290.00"))
                .estatus(EstatusLecturaAgua.APROBADA).build();

        when(lecturaAguaRepository.findByTenantIdAndCasaIdAndEstatusOrderByPeriodoAnioDescPeriodoMesDesc(
                eq(tenantId), eq(casaEntity.getId()), eq(EstatusLecturaAgua.APROBADA), any()))
                .thenReturn(List.of(dic2026, nov2026, oct2026));
        when(lecturaAguaRepository.findByTenantIdAndCasaIdAndEstatusAndPeriodoAnioInOrderByPeriodoAnioAscPeriodoMesAsc(
                eq(tenantId), eq(casaEntity.getId()), eq(EstatusLecturaAgua.APROBADA), eq(List.of(2025, 2026))))
                .thenReturn(List.of(nov2025, oct2026, nov2026, dic2026));

        AmenidadEntity salon = AmenidadEntity.builder().id(UUID.randomUUID()).nombre("Casa Club").build();
        ReservaAmenidadEntity eventoComunitario = ReservaAmenidadEntity.builder()
                .id(UUID.randomUUID())
                .amenidad(salon)
                .casa(casaEntity)
                .fechaEvento(LocalDate.now().plusDays(3))
                .horaInicio(LocalTime.of(14, 0))
                .horaFin(LocalTime.of(19, 0))
                .estatus(EstatusReserva.CONFIRMADA)
                .build();
        when(reservaAmenidadRepository.findByTenantIdAndFechaEventoGreaterThanEqualAndEstatusNotInOrderByFechaEventoAscHoraInicioAsc(
                eq(tenantId), any(), any(), any()))
                .thenReturn(List.of(eventoComunitario));

        DocumentoCondominioEntity doc = DocumentoCondominioEntity.builder()
                .id(UUID.randomUUID()).titulo("Reglamento 2026").categoria("REGLAMENTOS")
                .archivoUrl("https://pub.r2.dev/reglamento.pdf").esPublicoResidentes(true).build();
        when(documentoCondominioRepository.findTop5ByTenantIdAndEsPublicoResidentesTrueOrderByCreatedAtDesc(tenantId))
                .thenReturn(List.of(doc));

        when(constanciaNoAdeudoRepository.findFirstByTenantIdAndCasaIdAndEstatusAndFechaCorteGreaterThanEqualOrderByFechaEmisionDesc(
                eq(tenantId), eq(casaEntity.getId()), eq(EstatusConstanciaNoAdeudo.EMITIDA), any()))
                .thenReturn(Optional.empty());
        when(usuarioCasaRepository.findByTenantIdAndCasaId(eq(tenantId), eq(casaEntity.getId()), any()))
                .thenReturn(new PageImpl<>(List.of(vinculacion)));

        DashboardResidenteDTO result = dashboardService.obtenerDashboardResidente(null, 2026, tenantId, usuarioId);

        assertNotNull(result);
        assertEquals("Casa 41", result.numeroCasa());
        assertEquals("AL_CORRIENTE", result.estatusMorosidad());
        assertEquals(0, new BigDecimal("125000.00").compareTo(result.transparenciaCondominio().saldoCajaGlobal()));
        assertEquals(0, new BigDecimal("121000.00").compareTo(result.transparenciaCondominio().saldoBanco()));
        assertEquals(0, new BigDecimal("4000.00").compareTo(result.transparenciaCondominio().saldoCajaChica()));
        assertEquals(6, result.transparenciaCondominio().flujoCajaUltimos6Meses().size());
        assertTrue(result.alertaFugaCasa().posibleFuga());
        assertEquals("POSIBLE_FUGA", result.alertaFugaCasa().nivelAlerta());
        assertEquals(12, result.consumoAguaComparativoAnual().size());
        ConsumoAguaComparativoMesDTO novComp = result.consumoAguaComparativoAnual().get(10);
        assertEquals(0, new BigDecimal("8.50").compareTo(novComp.consumoAnioAnteriorM3()));
        assertEquals(0, new BigDecimal("10.00").compareTo(novComp.consumoAnioActualM3()));
        assertTrue(result.estadoConstanciaNoAdeudo().puedeSolicitar());
        assertEquals(1, result.calendarioAmenidadesProximas().size());
        assertTrue(result.calendarioAmenidadesProximas().get(0).esMiCasa());
        assertEquals(1, result.documentosRecientes().size());
    }

    @Test
    @DisplayName("Dashboard Admin: cálculo batch excluyendo áreas comunes, saldo global, egresos por categoría, semáforo fuga y 8 pendientes")
    void testObtenerDashboardAdminCompleto() {
        CasaEntity casaDeudora = CasaEntity.builder()
                .id(UUID.randomUUID()).tenantId(tenantId).numeroIdentificador("Casa 2")
                .esAreaComun(false).estatus(EstatusCasa.ACTIVA).build();

        when(casaRepository.findByTenantIdAndEstatus(tenantId, EstatusCasa.ACTIVA))
                .thenReturn(List.of(casaEntity, casaDeudora, casetaEntity));

        when(cargoCasaRepository.calcularTotalAdeudoPorCasas(eq(tenantId), any(), argThat(l -> l.size() == 3)))
                .thenReturn(List.of(
                        new Object[]{casaEntity.getId(), BigDecimal.ZERO},
                        new Object[]{casaDeudora.getId(), new BigDecimal("1200.00")}));
        when(cargoCasaRepository.calcularTotalAdeudoPorCasas(eq(tenantId), any(), eq(List.of(EstatusCargo.VENCIDO))))
                .thenReturn(List.<Object[]>of(new Object[]{casaDeudora.getId(), new BigDecimal("700.00")}));
        when(cargoCasaRepository.sumMontoPendientePorTenantAndEstatus(tenantId, EstatusCargo.VENCIDO))
                .thenReturn(new BigDecimal("700.00"));

        when(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimiento(tenantId, TipoMovimientoCaja.INGRESO))
                .thenReturn(new BigDecimal("200000.00"));
        when(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimiento(tenantId, TipoMovimientoCaja.EGRESO))
                .thenReturn(new BigDecimal("50000.00"));
        when(movimientoCajaRepository.sumMontoByTenantIdAndFondoAndTipoMovimiento(tenantId, FondoCaja.BANCO, TipoMovimientoCaja.INGRESO))
                .thenReturn(new BigDecimal("194000.00"));
        when(movimientoCajaRepository.sumMontoByTenantIdAndFondoAndTipoMovimiento(tenantId, FondoCaja.BANCO, TipoMovimientoCaja.EGRESO))
                .thenReturn(new BigDecimal("48000.00"));
        when(movimientoCajaRepository.sumMontoByTenantIdAndFondoAndTipoMovimiento(tenantId, FondoCaja.CAJA_CHICA, TipoMovimientoCaja.INGRESO))
                .thenReturn(new BigDecimal("6000.00"));
        when(movimientoCajaRepository.sumMontoByTenantIdAndFondoAndTipoMovimiento(tenantId, FondoCaja.CAJA_CHICA, TipoMovimientoCaja.EGRESO))
                .thenReturn(new BigDecimal("2000.00"));
        when(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(eq(tenantId), any(), any(), any()))
                .thenReturn(new BigDecimal("25000.00"));
        when(movimientoCajaRepository.sumPorCategoriaYTipoEnRango(eq(tenantId), eq(TipoMovimientoCaja.EGRESO), any(), any()))
                .thenReturn(List.<Object[]>of(new Object[]{"VIGILANCIA", new BigDecimal("15000.00"), 1L}));

        when(usuarioCasaRepository.findByTenantIdAndEstatusAprobacion(eq(tenantId), eq(EstatusAprobacion.PENDIENTE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        when(solicitudDispositivoRepository.countByTenantIdAndEstatus(eq(tenantId), any())).thenReturn(2L);
        when(pagoRepository.countByTenantIdAndEstatusPago(tenantId, EstatusPago.PENDIENTE_CONCILIACION)).thenReturn(1L);
        when(multaRepository.countByTenantIdAndEstatus(eq(tenantId), any())).thenReturn(3L);
        when(reservaAmenidadRepository.countByTenantIdAndEstatus(tenantId, EstatusReserva.PENDIENTE_APROBACION)).thenReturn(4L);
        when(constanciaNoAdeudoRepository.countByTenantIdAndEstatus(tenantId, EstatusConstanciaNoAdeudo.PENDIENTE_APROBACION)).thenReturn(2L);
        when(inventarioDispositivoRepository.findByTenantId(tenantId)).thenReturn(List.of(
                InventarioDispositivoEntity.builder().activo(true).controlarStock(true).stockFisico(2).stockReservado(0).stockMinimoAlerta(3).build()));
        when(lecturaAguaRepository.countByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(tenantId, 2026, 9, EstatusLecturaAgua.BORRADOR))
                .thenReturn(5L);

        when(lecturaAguaRepository.sumConsumoM3PorPeriodo(tenantId, 2026, 9)).thenReturn(new BigDecimal("450.00"));
        when(macroMedidorLecturaRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 9))
                .thenReturn(Optional.of(MacroMedidorLecturaEntity.builder().consumoTotalM3(new BigDecimal("500.00")).build()));
        when(macroMedidorLecturaRepository.findByTenantIdAndPeriodoAnioIn(tenantId, List.of(2025, 2026)))
                .thenReturn(List.of(
                        MacroMedidorLecturaEntity.builder().periodoAnio(2025).periodoMes(9).consumoTotalM3(new BigDecimal("480.00")).build(),
                        MacroMedidorLecturaEntity.builder().periodoAnio(2026).periodoMes(9).consumoTotalM3(new BigDecimal("500.00")).montoReciboOficial(new BigDecimal("18500.00")).build()));

        DashboardAdminDTO result = dashboardService.obtenerDashboardAdmin(2026, 9, tenantId);

        assertEquals(2L, result.totalCasasActivas()); // Excluye Caseta (esAreaComun=true)
        assertEquals(1L, result.totalCasasAlCorriente());
        assertEquals(1L, result.totalCasasMorosas());
        assertEquals(0, new BigDecimal("50.00").compareTo(result.porcentajeMorosidad()));
        assertEquals(0, new BigDecimal("150000.00").compareTo(result.saldoCajaGlobal()));
        assertEquals(0, new BigDecimal("146000.00").compareTo(result.saldoBanco()));
        assertEquals(0, new BigDecimal("4000.00").compareTo(result.saldoCajaChica()));
        assertEquals("ALERTA", result.estatusFugaAgua()); // 50/500 = 10% -> ALERTA
        assertEquals(1, result.egresosPorCategoriaMes().size());
        assertEquals(4L, result.pendientes().reservasAmenidadesPendientes());
        assertEquals(2L, result.pendientes().constanciasNoAdeudoPendientes());
        assertEquals(1L, result.pendientes().dispositivosStockBajo());
        assertEquals(5L, result.pendientes().lecturasAguaBorradorMes());
        assertEquals(12, result.consumoMacroAguaComparativoAnual().size());
        ConsumoAguaComparativoMesDTO sepMacro = result.consumoMacroAguaComparativoAnual().get(8);
        assertEquals(0, new BigDecimal("480.00").compareTo(sepMacro.consumoAnioAnteriorM3()));
        assertEquals(0, new BigDecimal("500.00").compareTo(sepMacro.consumoAnioActualM3()));
        assertEquals(0, new BigDecimal("18500.00").compareTo(sepMacro.montoAnioActual()));
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("PDF Estado de Cuenta del Condominio: desglose transparente por unidad sin PII (mensual y anual)")
    void testGenerarPdfEstadoCuentaCondominio() {
        CasaEntity casa2 = CasaEntity.builder()
                .id(UUID.randomUUID()).tenantId(tenantId).numeroIdentificador("Casa 2")
                .esAreaComun(false).estatus(EstatusCasa.ACTIVA).build();

        when(casaRepository.findByTenantIdAndEstatus(tenantId, EstatusCasa.ACTIVA))
                .thenReturn(List.of(casa2, casaEntity, casetaEntity));
        when(cargoCasaRepository.calcularTotalAdeudoPorCasas(eq(tenantId), any(), argThat(l -> l.size() == 3)))
                .thenReturn(List.of(
                        new Object[]{casaEntity.getId(), BigDecimal.ZERO},
                        new Object[]{casa2.getId(), new BigDecimal("500.00")}));
        when(cargoCasaRepository.calcularTotalAdeudoPorCasas(eq(tenantId), any(), eq(List.of(EstatusCargo.VENCIDO))))
                .thenReturn(Collections.emptyList());

        CargoCasaEntity cMtto = CargoCasaEntity.builder()
                .casa(casaEntity).tipoCargo(TipoCargo.MTTO).montoPagado(new BigDecimal("200.00")).build();
        CargoCasaEntity cAgua = CargoCasaEntity.builder()
                .casa(casaEntity).tipoCargo(TipoCargo.AGUA).montoPagado(new BigDecimal("470.87")).build();
        when(cargoCasaRepository.findByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatusNot(
                tenantId, 2026, 12, EstatusCargo.CANCELADO))
                .thenReturn(List.of(cMtto, cAgua));

        when(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimiento(eq(tenantId), any()))
                .thenReturn(new BigDecimal("50000.00"));
        when(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(eq(tenantId), any(), any(), any()))
                .thenReturn(new BigDecimal("10000.00"));
        when(movimientoCajaRepository.sumPorCategoriaYTipoEnRango(eq(tenantId), eq(TipoMovimientoCaja.EGRESO), any(), any()))
                .thenReturn(Collections.emptyList());
        when(movimientoCajaRepository.findByTenantIdAndFechaMovimientoBetweenOrderByFechaMovimientoAsc(eq(tenantId), any(), any()))
                .thenReturn(Collections.emptyList());
        when(tenantBrandingService.obtenerBranding(tenantId)).thenReturn(new TenantBrandingDTO("Mallorca 1", null));
        when(pdfGeneratorService.generatePdfFromTemplate(eq("pdf/estado_cuenta_condominio"), any()))
                .thenReturn("%PDF-1.4".getBytes());

        byte[] pdf = dashboardService.generarPdfEstadoCuentaCondominio(2026, 12, tenantId);
        assertNotNull(pdf);

        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(pdfGeneratorService).generatePdfFromTemplate(eq("pdf/estado_cuenta_condominio"), captor.capture());
        List<Map<String, Object>> unidades = (List<Map<String, Object>>) captor.getValue().get("unidades");
        assertEquals(2, unidades.size()); // Caseta excluida; Casa 2 ordenada antes que Casa 41
        assertEquals("Casa 2", unidades.get(0).get("numeroCasa"));
        assertEquals("CON_ADEUDO", unidades.get(0).get("estatus"));
        assertEquals("Casa 41", unidades.get(1).get("numeroCasa"));
        assertEquals("AL_CORRIENTE", unidades.get(1).get("estatus"));
        assertFalse((Boolean) captor.getValue().get("esAnual"));
    }
}
