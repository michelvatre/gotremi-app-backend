package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.EstadoCuentaCasaDTO;
import com.gotremi.modules.condominio.dto.SaldoAbonoRequestDTO;
import com.gotremi.modules.condominio.dto.SaldoAjusteManualRequestDTO;
import com.gotremi.modules.condominio.dto.SaldoDevolucionRequestDTO;
import com.gotremi.modules.condominio.dto.SaldoMovimientoResponseDTO;
import com.gotremi.modules.condominio.dto.SaldoReversaRequestDTO;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.SaldoCasaMovimientoEntity;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.TipoAjusteSaldo;
import com.gotremi.modules.condominio.enums.TipoMovimientoSaldo;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.PagoDetalleCargoRepository;
import com.gotremi.modules.condominio.repository.PagoRepository;
import com.gotremi.modules.condominio.repository.SaldoCasaMovimientoRepository;
import com.gotremi.modules.condominio.service.impl.SaldoCasaServiceImpl;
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
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SaldoCasaServiceTest {

    @Mock
    private CasaRepository casaRepository;

    @Mock
    private SaldoCasaMovimientoRepository saldoMovimientoRepository;

    @Mock
    private CargoCasaRepository cargoCasaRepository;

    @Mock
    private com.gotremi.modules.condominio.repository.UsuarioCasaRepository usuarioCasaRepository;

    @Mock
    private com.gotremi.core.pdf.service.PdfGeneratorService pdfGeneratorService;

    @Mock
    private PagoRepository pagoRepository;

    @Mock
    private PagoDetalleCargoRepository pagoDetalleCargoRepository;

    @InjectMocks
    private SaldoCasaServiceImpl saldoCasaService;

    private static final String TENANT_ID = "tenant-condominio-1";
    private static final UUID USUARIO_ID = UUID.randomUUID();
    private static final UUID CASA_ID = UUID.randomUUID();

    @Test
    @DisplayName("Debe abonar saldo a favor y amortizar automáticamente cargos pendientes en orden FIFO")
    void abonarSaldoAFavor_ConAmortizacionFIFO() {
        SaldoAbonoRequestDTO request = new SaldoAbonoRequestDTO(
                CASA_ID,
                new BigDecimal("2000.00"),
                "Abono SPEI",
                null
        );

        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 21")
                .saldoAFavor(BigDecimal.ZERO)
                .totalAdeudo(new BigDecimal("1200.00"))
                .build();

        CargoCasaEntity cargoPendiente = CargoCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .casa(casa)
                .concepto("Mantenimiento Septiembre")
                .montoOriginal(new BigDecimal("1200.00"))
                .montoTotal(new BigDecimal("1200.00"))
                .montoPagado(BigDecimal.ZERO)
                .montoPendiente(new BigDecimal("1200.00"))
                .estatus(EstatusCargo.PENDIENTE)
                .build();

        when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
        when(saldoMovimientoRepository.save(any(SaldoCasaMovimientoEntity.class))).thenAnswer(inv -> {
            SaldoCasaMovimientoEntity entity = inv.getArgument(0);
            entity.setId(UUID.randomUUID());
            return entity;
        });
        when(cargoCasaRepository.findCargosPendientesPorCasaOrdenados(eq(TENANT_ID), eq(CASA_ID), any()))
                .thenReturn(List.of(cargoPendiente));
        when(cargoCasaRepository.sumMontoPendientePorCasa(any(), any(), any())).thenReturn(BigDecimal.ZERO);

        SaldoMovimientoResponseDTO response = saldoCasaService.abonarSaldoAFavor(request, TENANT_ID, USUARIO_ID);

        assertThat(response).isNotNull();
        assertThat(cargoPendiente.getEstatus()).isEqualTo(EstatusCargo.PAGADO);
        assertThat(cargoPendiente.getMontoPendiente()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(casa.getSaldoAFavor()).isEqualByComparingTo(new BigDecimal("800.00")); // 2000 - 1200
        verify(saldoMovimientoRepository, times(2)).save(any()); // 1 abono + 1 débito por amortización
    }

    @Test
    @DisplayName("Debe consultar estado de cuenta consolidado de la casa")
    void consultarEstadoCuentaCasa_Exitoso() {
        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 21")
                .calleManzana("Av. Los Sauces")
                .saldoAFavor(new BigDecimal("500.00"))
                .totalAdeudo(new BigDecimal("1200.00"))
                .build();

        when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
        when(cargoCasaRepository.findCargosPendientesPorCasaOrdenados(eq(TENANT_ID), eq(CASA_ID), any()))
                .thenReturn(List.of());
        when(saldoMovimientoRepository.findByTenantIdAndCasaIdAndTipoMovimiento(eq(TENANT_ID), eq(CASA_ID), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        EstadoCuentaCasaDTO estadoCuenta = saldoCasaService.consultarEstadoCuentaCasa(CASA_ID, TENANT_ID);

        assertThat(estadoCuenta).isNotNull();
        assertThat(estadoCuenta.numeroCasa()).isEqualTo("Casa 21");
        assertThat(estadoCuenta.saldoAFavor()).isEqualByComparingTo(new BigDecimal("500.00"));
        assertThat(estadoCuenta.totalAdeudo()).isEqualByComparingTo(new BigDecimal("1200.00"));
    }

    @Test
    @DisplayName("Debe consultar estado de cuenta paginado y filtrado manteniendo el totalAdeudo global intacto")
    void consultarEstadoCuentaCasa_ConFiltrosYPaginacion_MantieneTotalAdeudoGlobal() {
        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 21")
                .calleManzana("Av. Los Sauces")
                .saldoAFavor(new BigDecimal("350.00"))
                .totalAdeudo(new BigDecimal("4500.00"))
                .build();

        CargoCasaEntity cargoMulta = CargoCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .casa(casa)
                .tipoCargo(com.gotremi.modules.condominio.enums.TipoCargo.MULTA)
                .concepto("Multa portón abierto Octubre")
                .periodoAnio(2026)
                .periodoMes(10)
                .montoOriginal(new BigDecimal("200.00"))
                .montoTotal(new BigDecimal("200.00"))
                .montoPagado(BigDecimal.ZERO)
                .montoPendiente(new BigDecimal("200.00"))
                .estatus(EstatusCargo.PENDIENTE)
                .build();

        SaldoCasaMovimientoEntity movAbono = SaldoCasaMovimientoEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .casa(casa)
                .tipoMovimiento(TipoMovimientoSaldo.ABONO)
                .monto(new BigDecimal("350.00"))
                .saldoAnterior(BigDecimal.ZERO)
                .saldoNuevo(new BigDecimal("350.00"))
                .motivo("Recarga de saldo a favor vía Mercado Pago")
                .fechaMovimiento(OffsetDateTime.now())
                .build();

        when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
        when(cargoCasaRepository.findCargosEstadoCuentaConFiltros(
                eq(TENANT_ID),
                eq(CASA_ID),
                eq(List.of(EstatusCargo.PENDIENTE)),
                eq(com.gotremi.modules.condominio.enums.TipoCargo.MULTA),
                eq(2026),
                eq(10),
                eq("portón"),
                any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(cargoMulta)));
        when(cargoCasaRepository.sumMontoPendientePorCasa(eq(TENANT_ID), eq(CASA_ID), any()))
                .thenReturn(new BigDecimal("4500.00"));
        when(saldoMovimientoRepository.findMovimientosConFiltros(
                eq(TENANT_ID),
                eq(CASA_ID),
                eq(TipoMovimientoSaldo.ABONO),
                eq("Recarga"),
                any(),
                any(),
                any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(movAbono)));

        EstadoCuentaCasaDTO estadoCuenta = saldoCasaService.consultarEstadoCuentaCasa(
                CASA_ID,
                TENANT_ID,
                "portón",
                com.gotremi.modules.condominio.enums.TipoCargo.MULTA,
                EstatusCargo.PENDIENTE,
                2026,
                10,
                0,
                5,
                TipoMovimientoSaldo.ABONO,
                "Recarga",
                java.time.LocalDate.of(2026, 10, 1),
                java.time.LocalDate.of(2026, 10, 31),
                0,
                5);

        assertThat(estadoCuenta).isNotNull();
        assertThat(estadoCuenta.totalAdeudo()).isEqualByComparingTo(new BigDecimal("4500.00"));
        assertThat(estadoCuenta.cargosPendientes()).hasSize(1);
        assertThat(estadoCuenta.cargosPendientes().getFirst().concepto()).isEqualTo("Multa portón abierto Octubre");
        assertThat(estadoCuenta.cargosPaginacion()).isNotNull();
        assertThat(estadoCuenta.cargosPaginacion().totalElements()).isEqualTo(1L);
        assertThat(estadoCuenta.ultimosMovimientosSaldo()).hasSize(1);
        assertThat(estadoCuenta.movimientosSaldoPaginacion()).isNotNull();
        assertThat(estadoCuenta.movimientosSaldoPaginacion().totalElements()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Debe consultar mi estado de cuenta encontrando la casa vinculada por defecto")
    void consultarMiEstadoCuenta_Exitoso() {
        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 21")
                .saldoAFavor(BigDecimal.ZERO)
                .totalAdeudo(BigDecimal.ZERO)
                .build();

        com.gotremi.modules.condominio.entity.UsuarioCasaEntity usuarioCasa = com.gotremi.modules.condominio.entity.UsuarioCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .usuarioId(USUARIO_ID)
                .casa(casa)
                .build();

        when(usuarioCasaRepository.findByTenantIdAndUsuarioIdAndEstatusIn(eq(TENANT_ID), eq(USUARIO_ID), any(), any()))
                .thenReturn(new PageImpl<>(List.of(usuarioCasa)));
        when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
        when(cargoCasaRepository.findCargosPendientesPorCasaOrdenados(eq(TENANT_ID), eq(CASA_ID), any()))
                .thenReturn(List.of());
        when(saldoMovimientoRepository.findByTenantIdAndCasaIdAndTipoMovimiento(eq(TENANT_ID), eq(CASA_ID), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        EstadoCuentaCasaDTO estadoCuenta = saldoCasaService.consultarMiEstadoCuenta(TENANT_ID, USUARIO_ID);

        assertThat(estadoCuenta).isNotNull();
        assertThat(estadoCuenta.numeroCasa()).isEqualTo("Casa 21");
    }

    @Test
    @DisplayName("Debe consultar mi estado de cuenta indicando una casa específica autorizada")
    void consultarMiEstadoCuenta_ConCasaIdEspecifica_Exitoso() {
        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 21")
                .saldoAFavor(BigDecimal.ZERO)
                .totalAdeudo(BigDecimal.ZERO)
                .build();

        when(usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                eq(TENANT_ID), eq(USUARIO_ID), eq(CASA_ID), any()))
                .thenReturn(true);
        when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
        when(cargoCasaRepository.findCargosPendientesPorCasaOrdenados(eq(TENANT_ID), eq(CASA_ID), any()))
                .thenReturn(List.of());
        when(saldoMovimientoRepository.findByTenantIdAndCasaIdAndTipoMovimiento(eq(TENANT_ID), eq(CASA_ID), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        EstadoCuentaCasaDTO estadoCuenta = saldoCasaService.consultarMiEstadoCuenta(CASA_ID, TENANT_ID, USUARIO_ID);

        assertThat(estadoCuenta).isNotNull();
        assertThat(estadoCuenta.numeroCasa()).isEqualTo("Casa 21");
    }

    @Test
    @DisplayName("Debe denegar acceso al consultar estado de cuenta de una casa ajena o no aprobada")
    void consultarMiEstadoCuenta_ConCasaIdAjena_LanzaAccesoDenegado() {
        UUID casaAjenaId = UUID.randomUUID();
        when(usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                eq(TENANT_ID), eq(USUARIO_ID), eq(casaAjenaId), any()))
                .thenReturn(false);

        assertThatThrownBy(() -> saldoCasaService.consultarMiEstadoCuenta(casaAjenaId, TENANT_ID, USUARIO_ID))
                .isInstanceOf(CondominioException.class);
    }

    @Test
    @DisplayName("Debe generar el PDF del estado de cuenta filtrando por año y mes")
    void generarPdfEstadoCuentaCasa_ConMesYAnio() {
        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 21")
                .saldoAFavor(new BigDecimal("500.00"))
                .totalAdeudo(new BigDecimal("1200.00"))
                .build();

        byte[] fakePdf = "%PDF-1.4 dummy content".getBytes();

        when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
        when(cargoCasaRepository.findCargosPorCasaYPeriodo(TENANT_ID, CASA_ID, 2026, 9)).thenReturn(List.of());
        when(saldoMovimientoRepository.findMovimientosPorCasaYRangoFechas(eq(TENANT_ID), eq(CASA_ID), any(), any()))
                .thenReturn(List.of());
        when(pdfGeneratorService.generatePdfFromTemplate(eq("pdf/estado_cuenta_casa"), any())).thenReturn(fakePdf);

        byte[] result = saldoCasaService.generarPdfEstadoCuentaCasa(CASA_ID, TENANT_ID, 2026, 9);

        assertThat(result).isNotNull();
        assertThat(result).isEqualTo(fakePdf);
        verify(pdfGeneratorService).generatePdfFromTemplate(eq("pdf/estado_cuenta_casa"), any());
    }

    @Test
    @DisplayName("Debe generar el PDF de mi estado de cuenta encontrando la casa vinculada")
    void generarPdfMiEstadoCuenta_Exitoso() {
        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 21")
                .saldoAFavor(BigDecimal.ZERO)
                .totalAdeudo(BigDecimal.ZERO)
                .build();

        com.gotremi.modules.condominio.entity.UsuarioCasaEntity usuarioCasa = com.gotremi.modules.condominio.entity.UsuarioCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .usuarioId(USUARIO_ID)
                .casa(casa)
                .build();

        byte[] fakePdf = "%PDF-1.4 dummy content".getBytes();

        when(usuarioCasaRepository.findByTenantIdAndUsuarioIdAndEstatusIn(eq(TENANT_ID), eq(USUARIO_ID), any(), any()))
                .thenReturn(new PageImpl<>(List.of(usuarioCasa)));
        when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
        when(cargoCasaRepository.findCargosPendientesPorCasaOrdenados(eq(TENANT_ID), eq(CASA_ID), any()))
                .thenReturn(List.of());
        when(saldoMovimientoRepository.findByTenantIdAndCasaIdAndTipoMovimiento(eq(TENANT_ID), eq(CASA_ID), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));
        when(pdfGeneratorService.generatePdfFromTemplate(eq("pdf/estado_cuenta_casa"), any())).thenReturn(fakePdf);

        byte[] result = saldoCasaService.generarPdfMiEstadoCuenta(TENANT_ID, USUARIO_ID, null, null);

        assertThat(result).isNotNull();
        assertThat(result).isEqualTo(fakePdf);
    }

    @Test
    @DisplayName("Debe generar el PDF de mi estado de cuenta con casaId explícito, año y mes validando límites exactos")
    void generarPdfMiEstadoCuenta_ConCasaIdAnioYMes_Exitoso() {
        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 21")
                .saldoAFavor(new BigDecimal("250.00"))
                .totalAdeudo(BigDecimal.ZERO)
                .build();

        byte[] fakePdf = "%PDF-1.4 october statement".getBytes();

        when(usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                eq(TENANT_ID), eq(USUARIO_ID), eq(CASA_ID), any()))
                .thenReturn(true);
        when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
        when(cargoCasaRepository.findCargosPorCasaYPeriodo(TENANT_ID, CASA_ID, 2026, 10)).thenReturn(List.of());
        when(saldoMovimientoRepository.findMovimientosPorCasaYRangoFechas(eq(TENANT_ID), eq(CASA_ID), any(), any()))
                .thenReturn(List.of());
        when(pdfGeneratorService.generatePdfFromTemplate(eq("pdf/estado_cuenta_casa"), any())).thenReturn(fakePdf);

        byte[] result = saldoCasaService.generarPdfMiEstadoCuenta(CASA_ID, TENANT_ID, USUARIO_ID, 2026, 10);

        ArgumentCaptor<OffsetDateTime> inicioCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        ArgumentCaptor<OffsetDateTime> finCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        verify(saldoMovimientoRepository).findMovimientosPorCasaYRangoFechas(
                eq(TENANT_ID), eq(CASA_ID), inicioCaptor.capture(), finCaptor.capture());

        assertThat(result).isEqualTo(fakePdf);
        assertThat(inicioCaptor.getValue().toLocalDate()).hasYear(2026).hasMonthValue(10).hasDayOfMonth(1);
        assertThat(finCaptor.getValue().toLocalDate()).hasYear(2026).hasMonthValue(10).hasDayOfMonth(31);
        assertThat(finCaptor.getValue().getNano()).isEqualTo(999_999_999);
    }

    @Test
    @DisplayName("Debe generar el PDF anual del estado de cuenta cubriendo hasta el último nanosegundo del año")
    void generarPdfEstadoCuentaCasa_SoloAnio_Exitoso() {
        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 21")
                .saldoAFavor(BigDecimal.ZERO)
                .totalAdeudo(BigDecimal.ZERO)
                .build();

        byte[] fakePdf = "%PDF-1.4 annual statement".getBytes();

        when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
        when(cargoCasaRepository.findCargosPorCasaYPeriodo(TENANT_ID, CASA_ID, 2026, null)).thenReturn(List.of());
        when(saldoMovimientoRepository.findMovimientosPorCasaYRangoFechas(eq(TENANT_ID), eq(CASA_ID), any(), any()))
                .thenReturn(List.of());
        when(pdfGeneratorService.generatePdfFromTemplate(eq("pdf/estado_cuenta_casa"), any())).thenReturn(fakePdf);

        byte[] result = saldoCasaService.generarPdfEstadoCuentaCasa(CASA_ID, TENANT_ID, 2026, null);

        ArgumentCaptor<OffsetDateTime> inicioCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        ArgumentCaptor<OffsetDateTime> finCaptor = ArgumentCaptor.forClass(OffsetDateTime.class);
        verify(saldoMovimientoRepository).findMovimientosPorCasaYRangoFechas(
                eq(TENANT_ID), eq(CASA_ID), inicioCaptor.capture(), finCaptor.capture());

        assertThat(result).isEqualTo(fakePdf);
        assertThat(inicioCaptor.getValue().toLocalDate()).hasYear(2026).hasMonthValue(1).hasDayOfMonth(1);
        assertThat(finCaptor.getValue().toLocalDate()).hasYear(2026).hasMonthValue(12).hasDayOfMonth(31);
        assertThat(finCaptor.getValue().getNano()).isEqualTo(999_999_999);
    }

    @Test
    @DisplayName("Debe denegar descarga de PDF de estado de cuenta cuando el residente solicita una casa ajena")
    void generarPdfMiEstadoCuenta_ConCasaIdAjena_LanzaAccesoDenegado() {
        UUID casaAjenaId = UUID.randomUUID();
        when(usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                eq(TENANT_ID), eq(USUARIO_ID), eq(casaAjenaId), any()))
                .thenReturn(false);

        assertThatThrownBy(() -> saldoCasaService.generarPdfMiEstadoCuenta(casaAjenaId, TENANT_ID, USUARIO_ID, 2026, 10))
                .isInstanceOf(CondominioException.class);
    }

    @Test
    @DisplayName("Debe reversar un abono con saldo a favor suficiente descontándolo directamente")
    void reversarAbono_SaldoSuficiente() {
        UUID abonoId = UUID.randomUUID();
        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 21")
                .saldoAFavor(new BigDecimal("2000.00"))
                .totalAdeudo(BigDecimal.ZERO)
                .build();

        SaldoCasaMovimientoEntity abonoMov = SaldoCasaMovimientoEntity.builder()
                .id(abonoId)
                .tenantId(TENANT_ID)
                .casa(casa)
                .tipoMovimiento(TipoMovimientoSaldo.ABONO)
                .monto(new BigDecimal("1000.00"))
                .esReversado(false)
                .build();

        SaldoReversaRequestDTO request = new SaldoReversaRequestDTO(
                "Captura errónea en casa 21 en lugar de casa 12",
                "https://storage.gotremi.com/docs/reversa.pdf"
        );

        when(saldoMovimientoRepository.findByTenantIdAndId(TENANT_ID, abonoId)).thenReturn(Optional.of(abonoMov));
        when(saldoMovimientoRepository.save(any(SaldoCasaMovimientoEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(cargoCasaRepository.sumMontoPendientePorCasa(any(), any(), any())).thenReturn(BigDecimal.ZERO);

        SaldoMovimientoResponseDTO response = saldoCasaService.reversarAbono(abonoId, request, TENANT_ID, USUARIO_ID);

        assertThat(response).isNotNull();
        assertThat(response.tipoMovimiento()).isEqualTo(TipoMovimientoSaldo.AJUSTE);
        assertThat(casa.getSaldoAFavor()).isEqualByComparingTo(new BigDecimal("1000.00")); // 2000 - 1000
        assertThat(abonoMov.getEsReversado()).isTrue();
    }

    @Test
    @DisplayName("Debe reversar un abono y reaperturar cargos pagados cuando el saldo ya fue consumido")
    void reversarAbono_ReaperturandoCargosAmortizados() {
        UUID abonoId = UUID.randomUUID();
        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 21")
                .saldoAFavor(BigDecimal.ZERO) // ya se consumió
                .totalAdeudo(BigDecimal.ZERO)
                .build();

        SaldoCasaMovimientoEntity abonoMov = SaldoCasaMovimientoEntity.builder()
                .id(abonoId)
                .tenantId(TENANT_ID)
                .casa(casa)
                .tipoMovimiento(TipoMovimientoSaldo.ABONO)
                .monto(new BigDecimal("1500.00"))
                .esReversado(false)
                .build();

        CargoCasaEntity cargoLiquidado = CargoCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .casa(casa)
                .concepto("Mantenimiento Agosto")
                .montoTotal(new BigDecimal("1500.00"))
                .montoPagado(new BigDecimal("1500.00"))
                .montoPendiente(BigDecimal.ZERO)
                .estatus(EstatusCargo.PAGADO)
                .build();

        SaldoReversaRequestDTO request = new SaldoReversaRequestDTO(
                "Cheque devuelto por fondos insuficientes en banco",
                null
        );

        when(saldoMovimientoRepository.findByTenantIdAndId(TENANT_ID, abonoId)).thenReturn(Optional.of(abonoMov));
        when(cargoCasaRepository.findCargosPagadosParaReversa(TENANT_ID, CASA_ID)).thenReturn(List.of(cargoLiquidado));
        when(cargoCasaRepository.sumMontoPendientePorCasa(any(), any(), any())).thenReturn(new BigDecimal("1500.00"));
        when(saldoMovimientoRepository.save(any(SaldoCasaMovimientoEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SaldoMovimientoResponseDTO response = saldoCasaService.reversarAbono(abonoId, request, TENANT_ID, USUARIO_ID);

        assertThat(response).isNotNull();
        assertThat(cargoLiquidado.getEstatus()).isEqualTo(EstatusCargo.PENDIENTE);
        assertThat(cargoLiquidado.getMontoPendiente()).isEqualByComparingTo(new BigDecimal("1500.00"));
        assertThat(cargoLiquidado.getMontoPagado()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(casa.getSaldoAFavor()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(abonoMov.getEsReversado()).isTrue();
    }

    @Test
    @DisplayName("Debe rechazar la reversa si el abono ya fue reversado previamente")
    void reversarAbono_YaReversado_LanzaExcepcion() {
        UUID abonoId = UUID.randomUUID();
        SaldoCasaMovimientoEntity abonoMov = SaldoCasaMovimientoEntity.builder()
                .id(abonoId)
                .tenantId(TENANT_ID)
                .tipoMovimiento(TipoMovimientoSaldo.ABONO)
                .monto(new BigDecimal("1000.00"))
                .esReversado(true) // ya reversado
                .build();

        SaldoReversaRequestDTO request = new SaldoReversaRequestDTO(
                "Intento de anulación duplicada",
                null
        );

        when(saldoMovimientoRepository.findByTenantIdAndId(TENANT_ID, abonoId)).thenReturn(Optional.of(abonoMov));

        assertThatThrownBy(() -> saldoCasaService.reversarAbono(abonoId, request, TENANT_ID, USUARIO_ID))
                .isInstanceOf(CondominioException.class);
    }

    @Test
    @DisplayName("Debe procesar la devolución de saldo a favor exitosamente")
    void devolverSaldoAFavor_Exitoso() {
        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 21")
                .saldoAFavor(new BigDecimal("3000.00"))
                .totalAdeudo(BigDecimal.ZERO)
                .build();

        SaldoDevolucionRequestDTO request = new SaldoDevolucionRequestDTO(
                CASA_ID,
                new BigDecimal("1500.00"),
                "Reembolso de saldo por venta y entrega de propiedad",
                "TRANSFERENCIA_SPEI",
                "SPEI-091823",
                "https://storage.gotremi.com/docs/spei.pdf"
        );

        when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
        when(saldoMovimientoRepository.save(any(SaldoCasaMovimientoEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SaldoMovimientoResponseDTO response = saldoCasaService.devolverSaldoAFavor(request, TENANT_ID, USUARIO_ID);

        assertThat(response).isNotNull();
        assertThat(response.tipoMovimiento()).isEqualTo(TipoMovimientoSaldo.DEVOLUCION);
        assertThat(casa.getSaldoAFavor()).isEqualByComparingTo(new BigDecimal("1500.00")); // 3000 - 1500
    }

    @Test
    @DisplayName("Debe rechazar la devolución si el monto supera el saldo disponible")
    void devolverSaldoAFavor_ExcedeSaldo_LanzaExcepcion() {
        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 21")
                .saldoAFavor(new BigDecimal("500.00"))
                .totalAdeudo(BigDecimal.ZERO)
                .build();

        SaldoDevolucionRequestDTO request = new SaldoDevolucionRequestDTO(
                CASA_ID,
                new BigDecimal("1000.00"), // excede 500
                "Reembolso superior al saldo",
                "TRANSFERENCIA_SPEI",
                null,
                null
        );

        when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));

        assertThatThrownBy(() -> saldoCasaService.devolverSaldoAFavor(request, TENANT_ID, USUARIO_ID))
                .isInstanceOf(CondominioException.class);
    }

    @Test
    @DisplayName("Debe registrar ajuste contable manual de crédito a favor")
    void ajustarSaldoManual_CreditoAFavor_Exitoso() {
        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 21")
                .saldoAFavor(new BigDecimal("200.00"))
                .totalAdeudo(BigDecimal.ZERO)
                .build();

        SaldoAjusteManualRequestDTO request = new SaldoAjusteManualRequestDTO(
                CASA_ID,
                TipoAjusteSaldo.CREDITO_A_FAVOR,
                new BigDecimal("300.00"),
                "Bonificación extraordinaria acordada en asamblea",
                null
        );

        when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
        when(saldoMovimientoRepository.save(any(SaldoCasaMovimientoEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(cargoCasaRepository.findCargosPendientesPorCasaOrdenados(any(), any(), any())).thenReturn(List.of());
        when(cargoCasaRepository.sumMontoPendientePorCasa(any(), any(), any())).thenReturn(BigDecimal.ZERO);

        SaldoMovimientoResponseDTO response = saldoCasaService.ajustarSaldoManual(request, TENANT_ID, USUARIO_ID);

        assertThat(response).isNotNull();
        assertThat(response.tipoMovimiento()).isEqualTo(TipoMovimientoSaldo.AJUSTE);
        assertThat(casa.getSaldoAFavor()).isEqualByComparingTo(new BigDecimal("500.00")); // 200 + 300
    }
}
