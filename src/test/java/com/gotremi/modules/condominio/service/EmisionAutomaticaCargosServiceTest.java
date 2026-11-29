package com.gotremi.modules.condominio.service;

import com.gotremi.core.notification.service.NotificationService;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.CatalogoConceptoEntity;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.FrecuenciaConcepto;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.enums.TipoUnidad;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.CatalogoConceptoRepository;
import com.gotremi.modules.condominio.repository.PagoDetalleCargoRepository;
import com.gotremi.modules.condominio.repository.PagoRepository;
import com.gotremi.modules.condominio.repository.SaldoCasaMovimientoRepository;
import com.gotremi.modules.condominio.repository.UsuarioCasaRepository;
import com.gotremi.modules.condominio.service.impl.EmisionAutomaticaCargosServiceImpl;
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
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmisionAutomaticaCargosServiceTest {

    @Mock
    private CatalogoConceptoRepository catalogoRepository;

    @Mock
    private CasaRepository casaRepository;

    @Mock
    private CargoCasaRepository cargoCasaRepository;

    @Mock
    private SaldoCasaMovimientoRepository saldoMovimientoRepository;

    @Mock
    private UsuarioCasaRepository usuarioCasaRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private PagoRepository pagoRepository;

    @Mock
    private PagoDetalleCargoRepository pagoDetalleCargoRepository;

    @InjectMocks
    private EmisionAutomaticaCargosServiceImpl emisionService;

    private final String tenantId = "tenant-test-1";
    private CasaEntity casa1;
    private CasaEntity casa2;
    private CatalogoConceptoEntity conceptoMantenimiento;

    @BeforeEach
    void setUp() {
        casa1 = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .numeroIdentificador("A-101")
                .tipoUnidad(TipoUnidad.CASA)
                .saldoAFavor(BigDecimal.ZERO)
                .totalAdeudo(BigDecimal.ZERO)
                .estatus(EstatusCasa.ACTIVA)
                .build();

        casa2 = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .numeroIdentificador("A-102")
                .tipoUnidad(TipoUnidad.CASA)
                .saldoAFavor(BigDecimal.ZERO)
                .totalAdeudo(BigDecimal.ZERO)
                .estatus(EstatusCasa.ACTIVA)
                .build();

        conceptoMantenimiento = CatalogoConceptoEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .clave("MANT_MENSUAL")
                .nombre("Mantenimiento Mensual")
                .tipoCargo(TipoCargo.MTTO)
                .montoBase(BigDecimal.valueOf(1200.00))
                .esRecurrente(true)
                .frecuencia(FrecuenciaConcepto.MENSUAL)
                .diaCorteSugerido(1)
                .diasParaVencimiento(10)
                .activo(true)
                .build();
    }

    @Test
    @DisplayName("Debe reconciliar y emitir cuotas recurrentes para todas las casas activas que no tengan cargo en el período")
    void testReconciliarYEmitirCargosRecurrentes_EmiteCargosFaltantes() {
        LocalDate fechaCorte = LocalDate.of(2026, 10, 2);

        when(catalogoRepository.findByTenantIdAndActivoTrueAndEsRecurrenteTrue(tenantId))
                .thenReturn(List.of(conceptoMantenimiento));
        when(casaRepository.findByTenantIdAndEstatus(eq(tenantId), eq(EstatusCasa.ACTIVA), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(casa1, casa2)));

        // Casa 1 ya tiene cargo para 10/2026, Casa 2 no
        when(cargoCasaRepository.existsByTenantIdAndCasaIdAndTipoCargoAndPeriodoAnioAndPeriodoMesAndEstatusNot(
                tenantId, casa1.getId(), TipoCargo.MTTO, 2026, 10, EstatusCargo.CANCELADO))
                .thenReturn(true);
        when(cargoCasaRepository.existsByTenantIdAndCasaIdAndTipoCargoAndPeriodoAnioAndPeriodoMesAndEstatusNot(
                tenantId, casa2.getId(), TipoCargo.MTTO, 2026, 10, EstatusCargo.CANCELADO))
                .thenReturn(false);

        when(cargoCasaRepository.save(any(CargoCasaEntity.class))).thenAnswer(i -> {
            CargoCasaEntity c = i.getArgument(0);
            c.setId(UUID.randomUUID());
            return c;
        });

        int cargosEmitidos = emisionService.reconciliarYEmitirCargosRecurrentes(fechaCorte, tenantId);

        assertEquals(1, cargosEmitidos);

        ArgumentCaptor<CargoCasaEntity> captor = ArgumentCaptor.forClass(CargoCasaEntity.class);
        verify(cargoCasaRepository, times(1)).save(captor.capture());

        CargoCasaEntity cargoGuardado = captor.getValue();
        assertEquals(casa2, cargoGuardado.getCasa());
        assertEquals(TipoCargo.MTTO, cargoGuardado.getTipoCargo());
        assertEquals(BigDecimal.valueOf(1200.00), cargoGuardado.getMontoOriginal());
        assertEquals(Integer.valueOf(2026), cargoGuardado.getPeriodoAnio());
        assertEquals(Integer.valueOf(10), cargoGuardado.getPeriodoMes());
        assertEquals(LocalDate.of(2026, 10, 11), cargoGuardado.getFechaVencimiento()); // 1 + 10 días
        assertEquals(EstatusCargo.PENDIENTE, cargoGuardado.getEstatus());
    }

    @Test
    @DisplayName("Debe ignorar conceptos cuyo día de corte sea posterior a la fecha de referencia")
    void testReconciliarYEmitirCargosRecurrentes_IgnoraConceptoSiNoHaLlegadoDiaCorte() {
        LocalDate fechaRef = LocalDate.of(2026, 10, 5);
        conceptoMantenimiento.setDiaCorteSugerido(15); // Día de corte el 15, hoy es 5

        when(catalogoRepository.findByTenantIdAndActivoTrueAndEsRecurrenteTrue(tenantId))
                .thenReturn(List.of(conceptoMantenimiento));

        int cargosEmitidos = emisionService.reconciliarYEmitirCargosRecurrentes(fechaRef, tenantId);

        assertEquals(0, cargosEmitidos);
        verify(casaRepository, never()).findByTenantIdAndEstatus(any(), any(), any());
        verify(cargoCasaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Debe amortizar automáticamente con saldo a favor si la casa dispone de crédito")
    void testReconciliarYEmitirCargosRecurrentes_AmortizaConSaldoAFavor() {
        LocalDate fechaCorte = LocalDate.of(2026, 10, 2);
        casa1.setSaldoAFavor(BigDecimal.valueOf(2000.00)); // Tiene $2,000 de saldo a favor

        when(catalogoRepository.findByTenantIdAndActivoTrueAndEsRecurrenteTrue(tenantId))
                .thenReturn(List.of(conceptoMantenimiento));
        when(casaRepository.findByTenantIdAndEstatus(eq(tenantId), eq(EstatusCasa.ACTIVA), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(casa1)));
        when(cargoCasaRepository.existsByTenantIdAndCasaIdAndTipoCargoAndPeriodoAnioAndPeriodoMesAndEstatusNot(
                tenantId, casa1.getId(), TipoCargo.MTTO, 2026, 10, EstatusCargo.CANCELADO))
                .thenReturn(false);

        when(cargoCasaRepository.save(any(CargoCasaEntity.class))).thenAnswer(i -> {
            CargoCasaEntity c = i.getArgument(0);
            c.setId(UUID.randomUUID());
            return c;
        });

        int cargosEmitidos = emisionService.reconciliarYEmitirCargosRecurrentes(fechaCorte, tenantId);

        assertEquals(1, cargosEmitidos);
        assertEquals(BigDecimal.valueOf(800.00), casa1.getSaldoAFavor()); // 2000 - 1200 = 800
        verify(saldoMovimientoRepository, times(1)).save(any());
        verify(pagoRepository, times(1)).save(any());
        verify(pagoDetalleCargoRepository, times(1)).save(any());
    }

    @Test
    @DisplayName("Seguridad: Debe bloquear cualquier intento de emitir cargos recurrentes para fechas futuras")
    void testReconciliarYEmitirCargosRecurrentes_BloqueaFechaFutura() {
        LocalDate fechaFutura = LocalDate.now().plusMonths(1);

        com.gotremi.modules.condominio.exception.CondominioException ex = assertThrows(
                com.gotremi.modules.condominio.exception.CondominioException.class,
                () -> emisionService.reconciliarYEmitirCargosRecurrentes(fechaFutura, tenantId)
        );

        assertEquals(
                com.gotremi.modules.condominio.exception.CondominioErrorCode.ERR_CARGO_PERIODO_RECURRENTE_NO_PERMITIDO.getCodError(),
                ex.getCodError()
        );
        verify(cargoCasaRepository, never()).save(any());
        verify(pagoRepository, never()).save(any());
    }
}
