package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.UsuarioCasaEntity;
import com.gotremi.modules.condominio.enums.EstatusAprobacion;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.EstatusPago;
import com.gotremi.modules.condominio.enums.TipoMovimientoCaja;
import com.gotremi.modules.condominio.enums.TipoRelacionUsuario;
import com.gotremi.modules.condominio.enums.TipoUnidad;
import com.gotremi.modules.condominio.repository.*;
import com.gotremi.modules.condominio.service.impl.DashboardServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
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

    @InjectMocks
    private DashboardServiceImpl dashboardService;

    private final String tenantId = "tenant-condo-demo";
    private final UUID usuarioId = UUID.randomUUID();
    private CasaEntity casaEntity;

    @BeforeEach
    void setUp() {
        casaEntity = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .numeroIdentificador("Casa 101")
                .tipoUnidad(TipoUnidad.CASA)
                .saldoAFavor(new BigDecimal("200.00"))
                .totalAdeudo(BigDecimal.ZERO)
                .estatus(EstatusCasa.ACTIVA)
                .build();
    }

    @Test
    @DisplayName("Debe generar Dashboard 360 de Residente con métricas y series de tiempo")
    void testObtenerDashboardResidente() {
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
                new BigDecimal("5.00"), BigDecimal.ZERO, 10, "PORCENTAJE_SALDO", true, null, true, OffsetDateTime.now()
        );
        when(morosidadService.obtenerRegla(casaEntity.getId(), tenantId)).thenReturn(reglaMock);

        when(cargoCasaRepository.findCargosPendientesPorCasaOrdenados(eq(tenantId), eq(casaEntity.getId()), any()))
                .thenReturn(Collections.emptyList());
        when(usuarioCasaRepository.findByTenantIdAndCasaId(eq(tenantId), eq(casaEntity.getId()), any()))
                .thenReturn(new PageImpl<>(List.of(vinculacion)));
        when(accesoDispositivoRepository.findByTenantIdAndCasaId(tenantId, casaEntity.getId()))
                .thenReturn(Collections.emptyList());
        when(cargoCasaRepository.findTop5ByTenantIdAndCasaIdOrderByCreatedAtDesc(tenantId, casaEntity.getId()))
                .thenReturn(Collections.emptyList());
        when(pagoRepository.findTop5ByTenantIdAndCasaIdOrderByCreatedAtDesc(tenantId, casaEntity.getId()))
                .thenReturn(Collections.emptyList());
        when(pagoRepository.findByTenantIdAndCasaIdAndEstatusPago(eq(tenantId), eq(casaEntity.getId()), eq(EstatusPago.APROBADO)))
                .thenReturn(Collections.emptyList());
        when(lecturaAguaRepository.findByTenantIdAndCasaIdOrderByPeriodoAnioDescPeriodoMesDesc(eq(tenantId), eq(casaEntity.getId()), any()))
                .thenReturn(Collections.emptyList());
        when(reservaAmenidadRepository.findByTenantIdAndCasaIdAndFechaEventoGreaterThanEqualOrderByFechaEventoAscHoraInicioAsc(eq(tenantId), eq(casaEntity.getId()), any()))
                .thenReturn(Collections.emptyList());

        DashboardResidenteDTO result = dashboardService.obtenerDashboardResidente(null, 2026, tenantId, usuarioId);

        assertNotNull(result);
        assertEquals("Casa 101", result.numeroCasa());
        assertEquals("AL_CORRIENTE", result.estatusMorosidad());
        assertEquals(0, result.totalAdeudo().compareTo(BigDecimal.ZERO));
        assertEquals(12, result.historialPagosAnual().size()); // 12 meses
    }

    @Test
    @DisplayName("Debe generar Dashboard Ejecutivo de Administrador con KPIs globales")
    void testObtenerDashboardAdmin() {
        when(casaRepository.countByTenantIdAndEstatus(tenantId, EstatusCasa.ACTIVA)).thenReturn(50L);
        when(casaRepository.findByTenantIdAndEstatus(tenantId, EstatusCasa.ACTIVA)).thenReturn(List.of(casaEntity));
        when(cargoCasaRepository.sumMontoPendientePorCasa(eq(tenantId), eq(casaEntity.getId()), any()))
                .thenReturn(BigDecimal.ZERO);
        when(cargoCasaRepository.sumMontoPendientePorTenantAndEstatus(tenantId, com.gotremi.modules.condominio.enums.EstatusCargo.VENCIDO))
                .thenReturn(BigDecimal.ZERO);

        when(movimientoCajaRepository.sumMontoByTenantIdAndTipoMovimientoAndFechas(eq(tenantId), any(TipoMovimientoCaja.class), any(OffsetDateTime.class), any(OffsetDateTime.class)))
                .thenReturn(new BigDecimal("25000.00"));

        when(usuarioCasaRepository.findByTenantIdAndEstatusAprobacion(eq(tenantId), eq(EstatusAprobacion.PENDIENTE), any(Pageable.class)))
                .thenReturn(new PageImpl<>(Collections.emptyList()));
        when(solicitudDispositivoRepository.countByTenantIdAndEstatus(eq(tenantId), any()))
                .thenReturn(2L);
        when(pagoRepository.countByTenantIdAndEstatusPago(eq(tenantId), eq(EstatusPago.PENDIENTE_CONCILIACION)))
                .thenReturn(1L);
        when(multaRepository.countByTenantIdAndEstatus(eq(tenantId), any()))
                .thenReturn(0L);

        when(lecturaAguaRepository.sumConsumoM3PorPeriodo(tenantId, 2026, 9))
                .thenReturn(new BigDecimal("450.00"));
        when(macroMedidorLecturaRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 9))
                .thenReturn(Optional.empty());

        DashboardAdminDTO result = dashboardService.obtenerDashboardAdmin(2026, 9, tenantId);

        assertNotNull(result);
        assertEquals(50L, result.totalCasasActivas());
        assertEquals(12, result.flujoCajaAnual().size());
        assertEquals(2L, result.pendientes().solicitudesDispositivos());
        assertEquals(1L, result.pendientes().pagosPendientesConciliacion());
    }
}
