package com.gotremi.modules.condominio.service;

import com.gotremi.core.notification.service.NotificationService;
import com.gotremi.modules.condominio.dto.ReglaMorosidadRequestDTO;
import com.gotremi.modules.condominio.dto.ReglaMorosidadResponseDTO;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.ReglaMorosidadEntity;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.enums.TipoUnidad;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.ReglaMorosidadRepository;
import com.gotremi.modules.condominio.repository.UsuarioCasaRepository;
import com.gotremi.modules.condominio.service.impl.MorosidadServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MorosidadServiceTest {

    @Mock
    private ReglaMorosidadRepository reglaMorosidadRepository;

    @Mock
    private CasaRepository casaRepository;

    @Mock
    private CargoCasaRepository cargoCasaRepository;

    @Mock
    private UsuarioCasaRepository usuarioCasaRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private MorosidadServiceImpl morosidadService;

    private final String tenantId = "tenant-test-1";
    private final UUID usuarioId = UUID.randomUUID();
    private CasaEntity casaEntity;

    @BeforeEach
    void setUp() {
        casaEntity = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .numeroIdentificador("A-101")
                .tipoUnidad(TipoUnidad.CASA)
                .saldoAFavor(BigDecimal.ZERO)
                .totalAdeudo(BigDecimal.ZERO)
                .build();
    }

    @Test
    @DisplayName("Debe guardar regla personalizada para una casa exitosamente")
    void testGuardarReglaPersonalizada() {
        ReglaMorosidadRequestDTO request = new ReglaMorosidadRequestDTO(
                casaEntity.getId(),
                new BigDecimal("7.50"),
                new BigDecimal("100.00"),
                5,
                "MIXTO",
                true,
                "Convenio por mora histórica",
                true
        );

        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId())).thenReturn(Optional.of(casaEntity));
        when(reglaMorosidadRepository.findReglaPorCasa(tenantId, casaEntity.getId())).thenReturn(Optional.empty());
        when(reglaMorosidadRepository.save(any(ReglaMorosidadEntity.class))).thenAnswer(i -> {
            ReglaMorosidadEntity r = i.getArgument(0);
            if (r.getId() == null) r.setId(UUID.randomUUID());
            return r;
        });

        ReglaMorosidadResponseDTO response = morosidadService.guardarRegla(request, tenantId, usuarioId);

        assertNotNull(response);
        assertEquals(new BigDecimal("7.50"), response.porcentajeRecargoMensual());
        assertEquals(new BigDecimal("100.00"), response.montoFijoRecargo());
        assertEquals(5, response.diasGracia());
        assertEquals("MIXTO", response.tipoCalculo());
        assertEquals(casaEntity.getId(), response.casaId());
    }

    @Test
    @DisplayName("Debe obtener regla por ID correctamente")
    void testObtenerReglaPorId() {
        UUID reglaId = UUID.randomUUID();
        ReglaMorosidadEntity regla = ReglaMorosidadEntity.builder()
                .id(reglaId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .porcentajeRecargoMensual(new BigDecimal("6.00"))
                .montoFijoRecargo(BigDecimal.ZERO)
                .diasGracia(7)
                .tipoCalculo("PORCENTAJE_SALDO")
                .aplicaRecargoAutomatico(true)
                .activo(true)
                .build();

        when(reglaMorosidadRepository.findByTenantIdAndId(tenantId, reglaId)).thenReturn(Optional.of(regla));

        ReglaMorosidadResponseDTO response = morosidadService.obtenerReglaPorId(reglaId, tenantId);

        assertNotNull(response);
        assertEquals(reglaId, response.id());
        assertEquals(new BigDecimal("6.00"), response.porcentajeRecargoMensual());
    }

    @Test
    @DisplayName("Debe actualizar una regla de morosidad existente")
    void testActualizarRegla() {
        UUID reglaId = UUID.randomUUID();
        ReglaMorosidadEntity regla = ReglaMorosidadEntity.builder()
                .id(reglaId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .porcentajeRecargoMensual(new BigDecimal("5.00"))
                .montoFijoRecargo(BigDecimal.ZERO)
                .diasGracia(10)
                .tipoCalculo("PORCENTAJE_SALDO")
                .aplicaRecargoAutomatico(true)
                .activo(true)
                .build();

        when(reglaMorosidadRepository.findByTenantIdAndId(tenantId, reglaId)).thenReturn(Optional.of(regla));
        when(reglaMorosidadRepository.save(any(ReglaMorosidadEntity.class))).thenAnswer(i -> i.getArgument(0));

        ReglaMorosidadRequestDTO updateDTO = new ReglaMorosidadRequestDTO(
                null,
                new BigDecimal("8.00"),
                new BigDecimal("50.00"),
                3,
                "MIXTO",
                true,
                "Actualización de asamblea 2026",
                true
        );

        ReglaMorosidadResponseDTO response = morosidadService.actualizarRegla(reglaId, updateDTO, tenantId, usuarioId);

        assertNotNull(response);
        assertEquals(new BigDecimal("8.00"), response.porcentajeRecargoMensual());
        assertEquals(new BigDecimal("50.00"), response.montoFijoRecargo());
        assertEquals(3, response.diasGracia());
        assertEquals("MIXTO", response.tipoCalculo());
        assertEquals("Actualización de asamblea 2026", response.motivoPersonalizacion());
    }

    @Test
    @DisplayName("Debe eliminar regla personalizada de casa")
    void testEliminarReglaPersonalizada() {
        UUID reglaId = UUID.randomUUID();
        ReglaMorosidadEntity regla = ReglaMorosidadEntity.builder()
                .id(reglaId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .porcentajeRecargoMensual(new BigDecimal("10.00"))
                .build();

        when(reglaMorosidadRepository.findByTenantIdAndId(tenantId, reglaId)).thenReturn(Optional.of(regla));

        morosidadService.eliminarRegla(reglaId, tenantId, usuarioId);

        verify(reglaMorosidadRepository, times(1)).delete(regla);
    }

    @Test
    @DisplayName("Debe lanzar excepción al intentar eliminar la regla global")
    void testEliminarReglaGlobalFalla() {
        UUID reglaId = UUID.randomUUID();
        ReglaMorosidadEntity reglaGlobal = ReglaMorosidadEntity.builder()
                .id(reglaId)
                .tenantId(tenantId)
                .casa(null) // Regla global
                .porcentajeRecargoMensual(new BigDecimal("5.00"))
                .build();

        when(reglaMorosidadRepository.findByTenantIdAndId(tenantId, reglaId)).thenReturn(Optional.of(reglaGlobal));

        assertThrows(CondominioException.class, () -> morosidadService.eliminarRegla(reglaId, tenantId, usuarioId));
        verify(reglaMorosidadRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Debe aplicar recargos a cargos vencidos que hayan superado los días de gracia")
    void testAplicarRecargosMorosidad() {
        LocalDate hoy = LocalDate.now();
        LocalDate vencimiento = hoy.minusDays(15); // Vencido hace 15 días

        CargoCasaEntity cargo = CargoCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .tipoCargo(TipoCargo.MTTO)
                .montoOriginal(new BigDecimal("1000.00"))
                .montoDescuento(BigDecimal.ZERO)
                .montoRecargo(BigDecimal.ZERO)
                .montoTotal(new BigDecimal("1000.00"))
                .montoPagado(BigDecimal.ZERO)
                .montoPendiente(new BigDecimal("1000.00"))
                .fechaVencimiento(vencimiento)
                .estatus(EstatusCargo.PENDIENTE)
                .build();

        when(cargoCasaRepository.findCargosVencidosParaMorosidad(eq(tenantId), anyList(), eq(hoy)))
                .thenReturn(List.of(cargo));

        // Regla global: 10% mensual, 5 días gracia, PORCENTAJE_SALDO
        ReglaMorosidadEntity reglaGlobal = ReglaMorosidadEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(null)
                .porcentajeRecargoMensual(new BigDecimal("10.00"))
                .montoFijoRecargo(BigDecimal.ZERO)
                .diasGracia(5)
                .tipoCalculo("PORCENTAJE_SALDO")
                .aplicaRecargoAutomatico(true)
                .activo(true)
                .build();

        when(reglaMorosidadRepository.findReglaPorCasa(tenantId, casaEntity.getId())).thenReturn(Optional.empty());
        when(reglaMorosidadRepository.findReglaGlobalTenant(tenantId)).thenReturn(Optional.of(reglaGlobal));
        when(cargoCasaRepository.sumMontoPendientePorCasa(eq(tenantId), eq(casaEntity.getId()), anyList()))
                .thenReturn(new BigDecimal("1100.00"));

        int aplicados = morosidadService.aplicarRecargosMorosidad(tenantId, usuarioId);

        assertEquals(1, aplicados);
        assertEquals(new BigDecimal("100.00"), cargo.getMontoRecargo()); // 10% de 1000
        assertEquals(new BigDecimal("1100.00"), cargo.getMontoTotal());
        assertEquals(new BigDecimal("1100.00"), cargo.getMontoPendiente());
        assertEquals(EstatusCargo.VENCIDO, cargo.getEstatus());
        assertEquals(new BigDecimal("1100.00"), casaEntity.getTotalAdeudo());
        verify(cargoCasaRepository, times(1)).save(cargo);
        verify(casaRepository, times(1)).save(casaEntity);
    }

    @Test
    @DisplayName("Debe ejecutar evaluación global multi-tenant para el scheduler y aplicar recargos a cargos VENCIDO sin recargo previo")
    void testAplicarRecargosMorosidadGlobal() {
        LocalDate hoy = LocalDate.now();
        LocalDate vencimiento = hoy.minusDays(12);

        CargoCasaEntity cargoVencidoSinRecargo = CargoCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .tipoCargo(TipoCargo.MULTA)
                .montoOriginal(new BigDecimal("100.00"))
                .montoDescuento(BigDecimal.ZERO)
                .montoRecargo(BigDecimal.ZERO)
                .montoTotal(new BigDecimal("100.00"))
                .montoPagado(BigDecimal.ZERO)
                .montoPendiente(new BigDecimal("100.00"))
                .fechaVencimiento(vencimiento)
                .estatus(EstatusCargo.VENCIDO)
                .build();

        when(cargoCasaRepository.findAllCargosVencidosParaMorosidad(anyList(), any(LocalDate.class)))
                .thenReturn(List.of(cargoVencidoSinRecargo));
        when(reglaMorosidadRepository.findReglaPorCasa(tenantId, casaEntity.getId())).thenReturn(Optional.empty());
        when(reglaMorosidadRepository.findReglaGlobalTenant(tenantId)).thenReturn(Optional.empty()); // Usa default: 5%, 10 días gracia
        when(cargoCasaRepository.sumMontoPendientePorCasa(eq(tenantId), eq(casaEntity.getId()), anyList()))
                .thenReturn(new BigDecimal("105.00"));

        int aplicados = morosidadService.aplicarRecargosMorosidadGlobal();

        assertEquals(1, aplicados);
        assertEquals(new BigDecimal("5.00"), cargoVencidoSinRecargo.getMontoRecargo());
        assertEquals(new BigDecimal("105.00"), cargoVencidoSinRecargo.getMontoPendiente());
        assertEquals(new BigDecimal("105.00"), casaEntity.getTotalAdeudo());
        verify(cargoCasaRepository, times(1)).save(cargoVencidoSinRecargo);
        verify(casaRepository, times(1)).save(casaEntity);
    }

    @Test
    @DisplayName("Debe marcar como VENCIDO sin aplicar recargo cuando el cargo aún está dentro de los días de gracia")
    void testCargoEnDiasDeGraciaSeMarcaVencidoSinRecargo() {
        LocalDate hoy = LocalDate.now();
        LocalDate vencimiento = hoy.minusDays(5); // Vencido hace 5 días, gracia default = 10 días

        CargoCasaEntity cargoEnGracia = CargoCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .tipoCargo(TipoCargo.MULTA)
                .montoOriginal(new BigDecimal("100.00"))
                .montoDescuento(BigDecimal.ZERO)
                .montoRecargo(BigDecimal.ZERO)
                .montoTotal(new BigDecimal("100.00"))
                .montoPagado(BigDecimal.ZERO)
                .montoPendiente(new BigDecimal("100.00"))
                .fechaVencimiento(vencimiento)
                .estatus(EstatusCargo.PENDIENTE)
                .build();

        when(cargoCasaRepository.findCargosVencidosParaMorosidad(eq(tenantId), anyList(), any(LocalDate.class)))
                .thenReturn(List.of(cargoEnGracia));
        when(reglaMorosidadRepository.findReglaPorCasa(tenantId, casaEntity.getId())).thenReturn(Optional.empty());
        when(reglaMorosidadRepository.findReglaGlobalTenant(tenantId)).thenReturn(Optional.empty());

        int aplicados = morosidadService.aplicarRecargosMorosidad(tenantId, usuarioId);

        assertEquals(0, aplicados);
        assertEquals(BigDecimal.ZERO, cargoEnGracia.getMontoRecargo());
        assertEquals(EstatusCargo.VENCIDO, cargoEnGracia.getEstatus());
        verify(cargoCasaRepository, times(1)).save(cargoEnGracia);
    }

    @Test
    @DisplayName("Debe auto-reconciliar totalAdeudo de la casa cuando el cargo ya tenía recargo previo pero la casa estaba desfasada")
    void testReconciliarTotalAdeudoCasaCuandoCargoYaTeniaRecargo() {
        casaEntity.setTotalAdeudo(new BigDecimal("100.00")); // Desfasado en BD

        CargoCasaEntity cargoYaConRecargo = CargoCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .tipoCargo(TipoCargo.MULTA)
                .montoOriginal(new BigDecimal("100.00"))
                .montoDescuento(BigDecimal.ZERO)
                .montoRecargo(new BigDecimal("2.00"))
                .montoTotal(new BigDecimal("102.00"))
                .montoPagado(BigDecimal.ZERO)
                .montoPendiente(new BigDecimal("102.00"))
                .fechaVencimiento(LocalDate.now().minusDays(8))
                .estatus(EstatusCargo.VENCIDO)
                .build();

        when(cargoCasaRepository.findAllCargosVencidosParaMorosidad(anyList(), any(LocalDate.class)))
                .thenReturn(List.of(cargoYaConRecargo));
        when(reglaMorosidadRepository.findReglaPorCasa(tenantId, casaEntity.getId())).thenReturn(Optional.empty());
        when(reglaMorosidadRepository.findReglaGlobalTenant(tenantId)).thenReturn(Optional.empty());
        when(cargoCasaRepository.sumMontoPendientePorCasa(eq(tenantId), eq(casaEntity.getId()), anyList()))
                .thenReturn(new BigDecimal("102.00"));

        int aplicados = morosidadService.aplicarRecargosMorosidadGlobal();

        assertEquals(0, aplicados);
        assertEquals(new BigDecimal("102.00"), casaEntity.getTotalAdeudo());
        verify(casaRepository, times(1)).save(casaEntity);
    }

    @Test
    @DisplayName("Debe condonar recargo de morosidad y recalcular el saldo pendiente")
    void testCondonarRecargo() {
        UUID cargoId = UUID.randomUUID();
        CargoCasaEntity cargoConRecargo = CargoCasaEntity.builder()
                .id(cargoId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .tipoCargo(TipoCargo.MTTO)
                .montoOriginal(new BigDecimal("1000.00"))
                .montoDescuento(BigDecimal.ZERO)
                .montoRecargo(new BigDecimal("150.00"))
                .montoTotal(new BigDecimal("1150.00"))
                .montoPagado(new BigDecimal("1000.00"))
                .montoPendiente(new BigDecimal("150.00"))
                .fechaVencimiento(LocalDate.now().minusDays(20))
                .estatus(EstatusCargo.PAGADO_PARCIAL)
                .build();

        when(cargoCasaRepository.findByTenantIdAndId(tenantId, cargoId)).thenReturn(Optional.of(cargoConRecargo));

        morosidadService.condonarRecargo(cargoId, "Acuerdo de condonación de asamblea", tenantId, usuarioId);

        assertEquals(0, cargoConRecargo.getMontoRecargo().compareTo(BigDecimal.ZERO));
        assertEquals(0, cargoConRecargo.getMontoTotal().compareTo(new BigDecimal("1000.00")));
        assertEquals(0, cargoConRecargo.getMontoPendiente().compareTo(BigDecimal.ZERO));
        assertEquals(EstatusCargo.PAGADO, cargoConRecargo.getEstatus());
        verify(cargoCasaRepository, times(1)).save(cargoConRecargo);
    }

    @Test
    @DisplayName("Debe fallar al condonar recargo si el cargo no tiene recargo aplicado")
    void testCondonarRecargoSinRecargoFalla() {
        UUID cargoId = UUID.randomUUID();
        CargoCasaEntity cargoSinRecargo = CargoCasaEntity.builder()
                .id(cargoId)
                .tenantId(tenantId)
                .montoRecargo(BigDecimal.ZERO)
                .build();

        when(cargoCasaRepository.findByTenantIdAndId(tenantId, cargoId)).thenReturn(Optional.of(cargoSinRecargo));

        assertThrows(CondominioException.class, () ->
                morosidadService.condonarRecargo(cargoId, "Condonación", tenantId, usuarioId));
    }

    @Test
    @DisplayName("Debe marcar como VENCIDO sin recargo ni notificación cuando MONTO_FIJO es 0.00 aunque haya superado los días de gracia")
    void testCargoVencidoConMontoFijoCeroPasaAVencidoSinNotificacion() {
        LocalDate hoy = LocalDate.now();
        LocalDate vencimiento = hoy.minusDays(15); // Superó los 8 días de gracia

        CargoCasaEntity cargoPendiente = CargoCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .tipoCargo(TipoCargo.MTTO)
                .montoOriginal(new BigDecimal("500.00"))
                .montoDescuento(BigDecimal.ZERO)
                .montoRecargo(BigDecimal.ZERO)
                .montoTotal(new BigDecimal("500.00"))
                .montoPagado(BigDecimal.ZERO)
                .montoPendiente(new BigDecimal("500.00"))
                .fechaVencimiento(vencimiento)
                .estatus(EstatusCargo.PENDIENTE)
                .build();

        ReglaMorosidadEntity reglaGlobalCero = ReglaMorosidadEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(null)
                .porcentajeRecargoMensual(new BigDecimal("3.00"))
                .montoFijoRecargo(new BigDecimal("0.00"))
                .diasGracia(8)
                .tipoCalculo("MONTO_FIJO")
                .aplicaRecargoAutomatico(true)
                .activo(true)
                .build();

        when(cargoCasaRepository.findCargosVencidosParaMorosidad(eq(tenantId), anyList(), eq(hoy)))
                .thenReturn(List.of(cargoPendiente));
        when(reglaMorosidadRepository.findReglaPorCasa(tenantId, casaEntity.getId())).thenReturn(Optional.empty());
        when(reglaMorosidadRepository.findReglaGlobalTenant(tenantId)).thenReturn(Optional.of(reglaGlobalCero));

        int aplicados = morosidadService.aplicarRecargosMorosidad(tenantId, usuarioId);

        assertEquals(0, aplicados);
        assertEquals(0, cargoPendiente.getMontoRecargo().compareTo(BigDecimal.ZERO));
        assertEquals(new BigDecimal("500.00"), cargoPendiente.getMontoTotal());
        assertEquals(new BigDecimal("500.00"), cargoPendiente.getMontoPendiente());
        assertEquals(EstatusCargo.VENCIDO, cargoPendiente.getEstatus());
        verify(cargoCasaRepository, times(1)).save(cargoPendiente);
        verifyNoInteractions(notificationService);
        verifyNoInteractions(usuarioCasaRepository);
    }
}
