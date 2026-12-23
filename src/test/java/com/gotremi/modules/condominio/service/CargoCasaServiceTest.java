package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.CargoCasaRequestDTO;
import com.gotremi.modules.condominio.dto.CargoCasaResponseDTO;
import com.gotremi.modules.condominio.dto.CargoKpiResponseDTO;
import com.gotremi.modules.condominio.dto.CargoMasivoRequestDTO;
import com.gotremi.core.notification.dto.NotificationRequestDTO;
import com.gotremi.core.notification.service.NotificationService;
import com.gotremi.core.storage.service.FileStorageService;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.MultaEntity;
import com.gotremi.modules.condominio.entity.UsuarioCasaEntity;
import com.gotremi.modules.condominio.enums.EstatusAprobacion;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.EstatusMulta;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.entity.CatalogoConceptoEntity;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.CatalogoConceptoRepository;
import com.gotremi.modules.condominio.repository.MultaRepository;
import com.gotremi.modules.condominio.repository.PagoDetalleCargoRepository;
import com.gotremi.modules.condominio.repository.PagoRepository;
import com.gotremi.modules.condominio.repository.SaldoCasaMovimientoRepository;
import com.gotremi.modules.condominio.repository.UsuarioCasaRepository;
import com.gotremi.modules.condominio.service.impl.CargoCasaServiceImpl;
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
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CargoCasaServiceTest {

    @Mock
    private CargoCasaRepository cargoCasaRepository;

    @Mock
    private CasaRepository casaRepository;

    @Mock
    private CatalogoConceptoRepository catalogoConceptoRepository;

    @Mock
    private SaldoCasaMovimientoRepository saldoMovimientoRepository;

    @Mock
    private FileStorageService fileStorageService;

    @Mock
    private NotificationService notificationService;

    @Mock
    private UsuarioCasaRepository usuarioCasaRepository;

    @Mock
    private MorosidadService morosidadService;

    @Mock
    private PagoRepository pagoRepository;

    @Mock
    private PagoDetalleCargoRepository pagoDetalleCargoRepository;

    @Mock
    private MultaRepository multaRepository;

    @InjectMocks
    private CargoCasaServiceImpl cargoCasaService;

    private static final String TENANT_ID = "tenant-condominio-1";
    private static final UUID USUARIO_ID = UUID.randomUUID();
    private static final UUID CASA_ID = UUID.randomUUID();

    @Test
    @DisplayName("Debe emitir cargo individual quedando PENDIENTE cuando la casa no tiene saldo a favor")
    void emitirCargoIndividual_SinSaldoAFavor() {
        LocalDate hoy = LocalDate.now();
        LocalDate vencimiento = hoy.plusDays(10);

        CargoCasaRequestDTO request = new CargoCasaRequestDTO(
                CASA_ID,
                TipoCargo.MTTO,
                null,
                "Mantenimiento Octubre 2026",
                2026,
                10,
                new BigDecimal("1200.00"),
                BigDecimal.ZERO,
                hoy,
                vencimiento
        );

        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 21")
                .saldoAFavor(BigDecimal.ZERO)
                .totalAdeudo(BigDecimal.ZERO)
                .build();

        when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
        when(cargoCasaRepository.save(any(CargoCasaEntity.class))).thenAnswer(inv -> {
            CargoCasaEntity entity = inv.getArgument(0);
            entity.setId(UUID.randomUUID());
            entity.setCreatedAt(OffsetDateTime.now());
            return entity;
        });
        when(cargoCasaRepository.sumMontoPendientePorCasa(any(), any(), any())).thenReturn(new BigDecimal("1200.00"));

        CargoCasaResponseDTO response = cargoCasaService.emitirCargoIndividual(request, TENANT_ID, USUARIO_ID);

        assertThat(response).isNotNull();
        assertThat(response.estatus()).isEqualTo(EstatusCargo.PENDIENTE);
        assertThat(response.montoPendiente()).isEqualByComparingTo(new BigDecimal("1200.00"));
        assertThat(casa.getTotalAdeudo()).isEqualByComparingTo(new BigDecimal("1200.00"));
    }

    @Test
    @DisplayName("Debe emitir cargo y quedar PAGADO con débito automático cuando hay saldo a favor suficiente")
    void emitirCargoIndividual_ConSaldoAFavorSuficiente() {
        LocalDate hoy = LocalDate.now();
        LocalDate vencimiento = hoy.plusDays(10);

        CargoCasaRequestDTO request = new CargoCasaRequestDTO(
                CASA_ID,
                TipoCargo.MTTO,
                null,
                "Mantenimiento Octubre 2026",
                2026,
                10,
                new BigDecimal("1200.00"),
                BigDecimal.ZERO,
                hoy,
                vencimiento
        );

        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 21")
                .saldoAFavor(new BigDecimal("3000.00"))
                .totalAdeudo(BigDecimal.ZERO)
                .build();

        when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
        when(cargoCasaRepository.save(any(CargoCasaEntity.class))).thenAnswer(inv -> {
            CargoCasaEntity entity = inv.getArgument(0);
            entity.setId(UUID.randomUUID());
            entity.setCreatedAt(OffsetDateTime.now());
            return entity;
        });
        when(cargoCasaRepository.sumMontoPendientePorCasa(any(), any(), any())).thenReturn(BigDecimal.ZERO);

        CargoCasaResponseDTO response = cargoCasaService.emitirCargoIndividual(request, TENANT_ID, USUARIO_ID);

        assertThat(response).isNotNull();
        assertThat(response.estatus()).isEqualTo(EstatusCargo.PAGADO);
        assertThat(response.montoPendiente()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(casa.getSaldoAFavor()).isEqualByComparingTo(new BigDecimal("1800.00"));
        verify(saldoMovimientoRepository).save(any());
    }

    @Test
    @DisplayName("Debe lanzar COND-CARG-003 si la fecha de vencimiento es anterior a la fecha de emisión")
    void emitirCargo_FechaInvalida_LanzaExcepcion() {
        LocalDate hoy = LocalDate.now();
        LocalDate vencimientoAyer = hoy.minusDays(1);

        CargoCasaRequestDTO request = new CargoCasaRequestDTO(
                CASA_ID,
                TipoCargo.MTTO,
                null,
                "Mantenimiento",
                2026,
                10,
                new BigDecimal("1200.00"),
                BigDecimal.ZERO,
                hoy,
                vencimientoAyer
        );

        CasaEntity casa = CasaEntity.builder().id(CASA_ID).tenantId(TENANT_ID).build();
        when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));

        assertThatThrownBy(() -> cargoCasaService.emitirCargoIndividual(request, TENANT_ID, USUARIO_ID))
                .isInstanceOf(CondominioException.class)
                .satisfies(ex -> {
                    CondominioException ce = (CondominioException) ex;
                    assertThat(ce.getCodError()).isEqualTo(CondominioErrorCode.ERR_CARGO_FECHA_INVALIDA.getCodError());
                });
    }

    @Test
    @DisplayName("Debe emitir cargos masivos a todas las casas activas")
    void emitirCargosMasivos_Exitoso() {
        CargoMasivoRequestDTO request = new CargoMasivoRequestDTO(
                TipoCargo.MTTO,
                "Mantenimiento Octubre 2026",
                2026,
                10,
                new BigDecimal("1200.00"),
                LocalDate.now(),
                LocalDate.now().plusDays(10)
        );

        CasaEntity casa1 = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 1")
                .saldoAFavor(BigDecimal.ZERO)
                .estatus(EstatusCasa.ACTIVA)
                .build();

        CasaEntity casa2 = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 2")
                .saldoAFavor(BigDecimal.ZERO)
                .estatus(EstatusCasa.ACTIVA)
                .build();

        when(casaRepository.findByTenantIdAndEstatus(eq(TENANT_ID), eq(EstatusCasa.ACTIVA), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(casa1, casa2)));

        int totalGenerados = cargoCasaService.emitirCargosMasivos(request, TENANT_ID, USUARIO_ID);

        assertThat(totalGenerados).isEqualTo(2);
        verify(cargoCasaRepository).saveAll(any());
    }

    @Test
    @DisplayName("Debe actualizar un cargo existente correctamente")
    void testActualizarCargoExitoso() {
        UUID cargoId = UUID.randomUUID();
        LocalDate hoy = LocalDate.now();
        LocalDate vencimiento = hoy.plusDays(15);

        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 21")
                .totalAdeudo(BigDecimal.ZERO)
                .build();

        CargoCasaEntity cargo = CargoCasaEntity.builder()
                .id(cargoId)
                .tenantId(TENANT_ID)
                .casa(casa)
                .tipoCargo(TipoCargo.MTTO)
                .concepto("Mantenimiento base")
                .periodoAnio(2026)
                .periodoMes(10)
                .montoOriginal(new BigDecimal("1000.00"))
                .montoDescuento(BigDecimal.ZERO)
                .montoRecargo(BigDecimal.ZERO)
                .montoTotal(new BigDecimal("1000.00"))
                .montoPagado(BigDecimal.ZERO)
                .montoPendiente(new BigDecimal("1000.00"))
                .fechaEmision(hoy)
                .fechaVencimiento(vencimiento)
                .estatus(EstatusCargo.PENDIENTE)
                .build();

        CargoCasaRequestDTO request = new CargoCasaRequestDTO(
                CASA_ID,
                TipoCargo.MTTO,
                null,
                "Mantenimiento ajustado con descuento",
                2026,
                10,
                new BigDecimal("1000.00"),
                new BigDecimal("100.00"),
                hoy,
                vencimiento
        );

        when(cargoCasaRepository.findByTenantIdAndId(TENANT_ID, cargoId)).thenReturn(Optional.of(cargo));
        when(cargoCasaRepository.save(any(CargoCasaEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(cargoCasaRepository.sumMontoPendientePorCasa(any(), any(), any())).thenReturn(new BigDecimal("900.00"));

        CargoCasaResponseDTO response = cargoCasaService.actualizarCargo(cargoId, request, TENANT_ID, USUARIO_ID);

        assertThat(response).isNotNull();
        assertThat(response.montoTotal()).isEqualByComparingTo(new BigDecimal("900.00"));
        assertThat(response.montoPendiente()).isEqualByComparingTo(new BigDecimal("900.00"));
        verify(cargoCasaRepository).save(cargo);
    }

    @Test
    @DisplayName("Debe forzar monto base del catálogo y calcular fecha de vencimiento cuando el concepto no es editable")
    void emitirCargoIndividual_ConConceptoMontoFijo_FuerzaMontoBaseYCalculaVencimiento() {
        UUID conceptoId = UUID.randomUUID();
        LocalDate hoy = LocalDate.now();

        // El admin captura erróneamente 250.00, pero el catálogo estipula 200.00 con monto no editable
        CargoCasaRequestDTO request = new CargoCasaRequestDTO(
                CASA_ID,
                conceptoId,
                null,
                null,
                null, // concepto en blanco para que tome el del catálogo
                2026,
                10,
                new BigDecimal("250.00"), // Captura errónea
                BigDecimal.ZERO,
                hoy,
                null // Sin fecha de vencimiento explícita (debe calcular fechaEmision + diasParaVencimiento)
        );

        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 41")
                .saldoAFavor(BigDecimal.ZERO)
                .totalAdeudo(BigDecimal.ZERO)
                .build();

        CatalogoConceptoEntity concepto = CatalogoConceptoEntity.builder()
                .id(conceptoId)
                .tenantId(TENANT_ID)
                .clave("MTTO_ORD")
                .nombre("Mantenimiento Ordinario")
                .tipoCargo(TipoCargo.MTTO)
                .montoBase(new BigDecimal("200.00"))
                .esMontoEditable(false) // FIJO
                .diasParaVencimiento(10)
                .activo(true)
                .build();

        when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
        when(catalogoConceptoRepository.findByTenantIdAndId(TENANT_ID, conceptoId)).thenReturn(Optional.of(concepto));
        when(cargoCasaRepository.save(any(CargoCasaEntity.class))).thenAnswer(inv -> {
            CargoCasaEntity entity = inv.getArgument(0);
            entity.setId(UUID.randomUUID());
            entity.setCreatedAt(OffsetDateTime.now());
            return entity;
        });
        when(cargoCasaRepository.sumMontoPendientePorCasa(any(), any(), any())).thenReturn(new BigDecimal("200.00"));

        CargoCasaResponseDTO response = cargoCasaService.emitirCargoIndividual(request, TENANT_ID, USUARIO_ID);

        assertThat(response).isNotNull();
        // Control antifraude: Debe prevalecer 200.00 del catálogo, ignorando los 250.00 erróneos capturados
        assertThat(response.montoOriginal()).isEqualByComparingTo(new BigDecimal("200.00"));
        assertThat(response.montoTotal()).isEqualByComparingTo(new BigDecimal("200.00"));
        assertThat(response.concepto()).isEqualTo("Mantenimiento Ordinario");
        assertThat(response.tipoCargo()).isEqualTo(TipoCargo.MTTO);
        assertThat(response.fechaVencimiento()).isEqualTo(hoy.plusDays(10));
        assertThat(response.conceptoId()).isEqualTo(conceptoId);
        assertThat(response.conceptoClave()).isEqualTo("MTTO_ORD");
    }

    @Test
    @DisplayName("Debe respetar monto capturado cuando el concepto del catálogo tiene esMontoEditable=true")
    void emitirCargoIndividual_ConConceptoMontoEditable_RespetaMontoPersonalizado() {
        UUID conceptoId = UUID.randomUUID();
        LocalDate hoy = LocalDate.now();

        CargoCasaRequestDTO request = new CargoCasaRequestDTO(
                CASA_ID,
                conceptoId,
                null,
                null,
                "Reparación extraordinaria de portón vehicular",
                2026,
                10,
                new BigDecimal("850.00"), // Monto editable especificado por el administrador
                BigDecimal.ZERO,
                hoy,
                hoy.plusDays(5)
        );

        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 12")
                .saldoAFavor(BigDecimal.ZERO)
                .totalAdeudo(BigDecimal.ZERO)
                .build();

        CatalogoConceptoEntity concepto = CatalogoConceptoEntity.builder()
                .id(conceptoId)
                .tenantId(TENANT_ID)
                .clave("REPARACION_PORTON")
                .nombre("Reparación a Instalaciones")
                .tipoCargo(TipoCargo.CUOTA_EXTRAORDINARIA)
                .montoBase(new BigDecimal("500.00"))
                .esMontoEditable(true) // EDITABLE
                .diasParaVencimiento(5)
                .activo(true)
                .build();

        when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
        when(catalogoConceptoRepository.findByTenantIdAndId(TENANT_ID, conceptoId)).thenReturn(Optional.of(concepto));
        when(cargoCasaRepository.save(any(CargoCasaEntity.class))).thenAnswer(inv -> {
            CargoCasaEntity entity = inv.getArgument(0);
            entity.setId(UUID.randomUUID());
            entity.setCreatedAt(OffsetDateTime.now());
            return entity;
        });
        when(cargoCasaRepository.sumMontoPendientePorCasa(any(), any(), any())).thenReturn(new BigDecimal("850.00"));

        CargoCasaResponseDTO response = cargoCasaService.emitirCargoIndividual(request, TENANT_ID, USUARIO_ID);

        assertThat(response).isNotNull();
        assertThat(response.montoOriginal()).isEqualByComparingTo(new BigDecimal("850.00"));
        assertThat(response.concepto()).isEqualTo("Reparación extraordinaria de portón vehicular");
        assertThat(response.tipoCargo()).isEqualTo(TipoCargo.CUOTA_EXTRAORDINARIA);
        assertThat(response.conceptoClave()).isEqualTo("REPARACION_PORTON");
    }

    @Test
    @DisplayName("Debe lanzar excepción si el concepto seleccionado está inactivo")
    void emitirCargoIndividual_ConConceptoInactivo_LanzaExcepcion() {
        UUID conceptoId = UUID.randomUUID();

        CargoCasaRequestDTO request = new CargoCasaRequestDTO(
                CASA_ID,
                conceptoId,
                null,
                null,
                null,
                2026,
                10,
                null,
                BigDecimal.ZERO,
                LocalDate.now(),
                null
        );

        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 12")
                .build();

        CatalogoConceptoEntity conceptoInactivo = CatalogoConceptoEntity.builder()
                .id(conceptoId)
                .tenantId(TENANT_ID)
                .clave("CUOTA_OBSOLETA")
                .nombre("Cuota Obsoleta")
                .tipoCargo(TipoCargo.MTTO)
                .montoBase(new BigDecimal("100.00"))
                .esMontoEditable(false)
                .activo(false) // INACTIVO
                .build();

        when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
        when(catalogoConceptoRepository.findByTenantIdAndId(TENANT_ID, conceptoId)).thenReturn(Optional.of(conceptoInactivo));

        assertThatThrownBy(() -> cargoCasaService.emitirCargoIndividual(request, TENANT_ID, USUARIO_ID))
                .isInstanceOf(CondominioException.class)
                .hasFieldOrPropertyWithValue("errorCode", CondominioErrorCode.ERR_CONCEPTO_INACTIVO);
    }

    @Test
    @DisplayName("obtenerKpisCargos: Retorna métricas globales calculadas correctamente")
    void obtenerKpisCargos_RetornaResumenCorrecto() {
        CargoKpiResponseDTO mockKpi = new CargoKpiResponseDTO(
                new BigDecimal("200.00"),
                new BigDecimal("200.00"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                2L,
                2L,
                0L,
                0L
        );

        when(cargoCasaRepository.calcularKpisCargos(
                eq(TENANT_ID), eq(CASA_ID), eq(TipoCargo.MTTO), eq(2026), eq(10), any(LocalDate.class)))
                .thenReturn(mockKpi);

        CargoKpiResponseDTO resultado = cargoCasaService.obtenerKpisCargos(
                TENANT_ID, CASA_ID, TipoCargo.MTTO, 2026, 10
        );

        assertThat(resultado).isNotNull();
        assertThat(resultado.totalEmitido()).isEqualByComparingTo("200.00");
        assertThat(resultado.totalPendiente()).isEqualByComparingTo("200.00");
        assertThat(resultado.totalVencido()).isEqualByComparingTo("0.00");
        assertThat(resultado.totalRecaudado()).isEqualByComparingTo("0.00");
        assertThat(resultado.totalRegistros()).isEqualTo(2L);
        assertThat(resultado.cuentasPendientes()).isEqualTo(2L);
        assertThat(resultado.cuentasVencidas()).isEqualTo(0L);
    }

    @Test
    @DisplayName("obtenerKpisCargos: Retorna objeto empty cuando repositorio devuelve null")
    void obtenerKpisCargos_CuandoRepositoryRetornaNull_RetornaKpisVacios() {
        when(cargoCasaRepository.calcularKpisCargos(
                eq(TENANT_ID), any(), any(), any(), any(), any(LocalDate.class)))
                .thenReturn(null);

        CargoKpiResponseDTO resultado = cargoCasaService.obtenerKpisCargos(
                TENANT_ID, null, null, null, null
        );

        assertThat(resultado).isNotNull();
        assertThat(resultado.totalEmitido()).isEqualByComparingTo("0");
        assertThat(resultado.totalPendiente()).isEqualByComparingTo("0");
        assertThat(resultado.totalVencido()).isEqualByComparingTo("0");
        assertThat(resultado.totalRecaudado()).isEqualByComparingTo("0");
        assertThat(resultado.totalRegistros()).isEqualTo(0L);
    }

    @Test
    @DisplayName("obtenerKpisCargos: Lanza excepción si tenantId es nulo o vacío")
    void obtenerKpisCargos_SinTenantId_LanzaExcepcion() {
        assertThatThrownBy(() -> cargoCasaService.obtenerKpisCargos("  ", null, null, null, null))
                .isInstanceOf(CondominioException.class)
                .hasFieldOrPropertyWithValue("errorCode", CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED);
    }

    @Test
    @DisplayName("emitirCargoIndividual: Guarda evidenciaUrl y despacha notificación a residentes activos")
    void emitirCargoIndividual_ConEvidenciaUrl_GuardaEvidenciaYNotificaResidentes() {
        String evidencia = "https://pub-r2.dev/foto_porton.jpg";
        CargoCasaRequestDTO request = new CargoCasaRequestDTO(
                CASA_ID,
                null,
                TipoCargo.MULTA,
                UUID.randomUUID(), // idReferencia de multa emitida por MultaService
                "Sanción portón abierto",
                2026,
                10,
                new BigDecimal("350.00"),
                BigDecimal.ZERO,
                LocalDate.now(),
                LocalDate.now().plusDays(10),
                evidencia
        );

        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 1")
                .estatus(EstatusCasa.ACTIVA)
                .saldoAFavor(BigDecimal.ZERO)
                .build();

        UsuarioCasaEntity residente = UsuarioCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .usuarioId(UUID.randomUUID())
                .casa(casa)
                .estatusAprobacion(EstatusAprobacion.APROBADO_DUENO)
                .build();

        when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
        when(usuarioCasaRepository.findResidentesActivosPorCasa(eq(TENANT_ID), eq(CASA_ID), any()))
                .thenReturn(List.of(residente));
        when(cargoCasaRepository.save(any(CargoCasaEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CargoCasaResponseDTO response = cargoCasaService.emitirCargoIndividual(request, TENANT_ID, USUARIO_ID);

        assertThat(response).isNotNull();
        assertThat(response.evidenciaUrl()).isEqualTo(evidencia);
        ArgumentCaptor<NotificationRequestDTO> notifCaptor = ArgumentCaptor.forClass(NotificationRequestDTO.class);
        verify(notificationService).sendNotification(notifCaptor.capture(), eq(TENANT_ID), eq("SYSTEM"));
        assertThat(notifCaptor.getValue().getMetadatos().get("accionUrl"))
                .isEqualTo("/cuentas/mi-cuenta?cargoId=" + response.id());
        assertThat(notifCaptor.getValue().getMetadatos().get("accionTexto"))
                .isEqualTo("Ver Detalle y Evidencia");
    }

    @Test
    @DisplayName("actualizarCargo: Al cambiar evidenciaUrl purga el archivo anterior de Cloudflare R2")
    void actualizarCargo_AlModificarEvidencia_EliminaArchivoPrevioDeR2() {
        UUID cargoId = UUID.randomUUID();
        String viejaEvidencia = "https://pub-r2.dev/antigua_foto.jpg";
        String nuevaEvidencia = "https://pub-r2.dev/nueva_foto.jpg";

        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 1")
                .estatus(EstatusCasa.ACTIVA)
                .build();

        CargoCasaEntity cargoExistente = CargoCasaEntity.builder()
                .id(cargoId)
                .tenantId(TENANT_ID)
                .casa(casa)
                .tipoCargo(TipoCargo.MULTA)
                .concepto("Multa inicial")
                .montoOriginal(new BigDecimal("300.00"))
                .montoTotal(new BigDecimal("300.00"))
                .montoPendiente(new BigDecimal("300.00"))
                .montoPagado(BigDecimal.ZERO)
                .estatus(EstatusCargo.PENDIENTE)
                .evidenciaUrl(viejaEvidencia)
                .build();

        CargoCasaRequestDTO updateRequest = new CargoCasaRequestDTO(
                CASA_ID,
                null,
                TipoCargo.MULTA,
                null,
                "Multa corregida",
                2026,
                10,
                new BigDecimal("300.00"),
                BigDecimal.ZERO,
                LocalDate.now(),
                LocalDate.now().plusDays(10),
                nuevaEvidencia
        );

        when(cargoCasaRepository.findByTenantIdAndId(TENANT_ID, cargoId)).thenReturn(Optional.of(cargoExistente));
        when(cargoCasaRepository.save(any(CargoCasaEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CargoCasaResponseDTO response = cargoCasaService.actualizarCargo(cargoId, updateRequest, TENANT_ID, USUARIO_ID);

        assertThat(response.evidenciaUrl()).isEqualTo(nuevaEvidencia);
        verify(fileStorageService).deleteFileByUrl(eq(viejaEvidencia), eq(true), eq(TENANT_ID), eq(USUARIO_ID.toString()), eq("127.0.0.1"));
    }

    @Test
    @DisplayName("cancelarCargo: Purgar archivo de evidencia en Cloudflare R2 y notifica a residentes")
    void cancelarCargo_ConEvidencia_EliminaArchivoDeR2YNotificaCancelacion() {
        UUID cargoId = UUID.randomUUID();
        String evidencia = "https://pub-r2.dev/evidencia_a_cancelar.jpg";

        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 1")
                .estatus(EstatusCasa.ACTIVA)
                .build();

        CargoCasaEntity cargo = CargoCasaEntity.builder()
                .id(cargoId)
                .tenantId(TENANT_ID)
                .casa(casa)
                .concepto("Sanción a cancelar")
                .montoTotal(new BigDecimal("400.00"))
                .montoPendiente(new BigDecimal("400.00"))
                .estatus(EstatusCargo.PENDIENTE)
                .evidenciaUrl(evidencia)
                .build();

        UsuarioCasaEntity residente = UsuarioCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .usuarioId(UUID.randomUUID())
                .casa(casa)
                .estatusAprobacion(EstatusAprobacion.APROBADO_DUENO)
                .build();

        when(cargoCasaRepository.findByTenantIdAndId(TENANT_ID, cargoId)).thenReturn(Optional.of(cargo));
        when(usuarioCasaRepository.findResidentesActivosPorCasa(eq(TENANT_ID), eq(CASA_ID), any()))
                .thenReturn(List.of(residente));

        cargoCasaService.cancelarCargo(cargoId, TENANT_ID, USUARIO_ID, "Error administrativo");

        assertThat(cargo.getEstatus()).isEqualTo(EstatusCargo.CANCELADO);
        assertThat(cargo.getEvidenciaUrl()).isNull();
        verify(fileStorageService).deleteFileByUrl(eq(evidencia), eq(true), eq(TENANT_ID), eq(USUARIO_ID.toString()), eq("127.0.0.1"));
        ArgumentCaptor<NotificationRequestDTO> cancelCaptor = ArgumentCaptor.forClass(NotificationRequestDTO.class);
        verify(notificationService).sendNotification(cancelCaptor.capture(), eq(TENANT_ID), eq("SYSTEM"));
        assertThat(cancelCaptor.getValue().getMetadatos().get("accionUrl"))
                .isEqualTo("/cuentas/mi-cuenta");
        assertThat(cancelCaptor.getValue().getMetadatos().get("accionTexto"))
                .isEqualTo("Ver Estado de Cuenta");
    }

    @Test
    @DisplayName("actualizarCargo: Actualiza fechaEmision, recalcula fechaVencimiento del concepto y evalúa morosidad si ya venció")
    void actualizarCargo_ActualizaFechaEmisionRecalculaVencimientoYEvaluaMorosidad() {
        UUID cargoId = UUID.randomUUID();
        UUID conceptoId = UUID.randomUUID();
        LocalDate hoy = LocalDate.now();
        LocalDate emisionPrevia = hoy.minusDays(2);
        LocalDate vencimientoPrevio = hoy.minusDays(1);
        LocalDate nuevaEmision = hoy.minusDays(4);

        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 41")
                .estatus(EstatusCasa.ACTIVA)
                .totalAdeudo(new BigDecimal("100.00"))
                .build();

        CatalogoConceptoEntity concepto = CatalogoConceptoEntity.builder()
                .id(conceptoId)
                .tenantId(TENANT_ID)
                .clave("MULTA_PORTON")
                .nombre("Multa Porton")
                .tipoCargo(TipoCargo.MULTA)
                .montoBase(new BigDecimal("100.00"))
                .esMontoEditable(false)
                .diasParaVencimiento(1)
                .activo(true)
                .build();

        CargoCasaEntity cargoExistente = CargoCasaEntity.builder()
                .id(cargoId)
                .tenantId(TENANT_ID)
                .casa(casa)
                .catalogoConcepto(concepto)
                .tipoCargo(TipoCargo.MULTA)
                .idReferencia(conceptoId)
                .concepto("Multa Porton")
                .periodoAnio(hoy.getYear())
                .periodoMes(hoy.getMonthValue())
                .montoOriginal(new BigDecimal("100.00"))
                .montoRecargo(BigDecimal.ZERO)
                .montoDescuento(BigDecimal.ZERO)
                .montoTotal(new BigDecimal("100.00"))
                .montoPagado(BigDecimal.ZERO)
                .montoPendiente(new BigDecimal("100.00"))
                .fechaEmision(emisionPrevia)
                .fechaVencimiento(vencimientoPrevio)
                .estatus(EstatusCargo.VENCIDO)
                .build();

        CargoCasaRequestDTO updateRequest = new CargoCasaRequestDTO(
                CASA_ID,
                conceptoId,
                null,
                null,
                "Multa Porton",
                hoy.getYear(),
                hoy.getMonthValue(),
                null,
                null,
                nuevaEmision,
                vencimientoPrevio,
                null
        );

        when(cargoCasaRepository.findByTenantIdAndId(TENANT_ID, cargoId)).thenReturn(Optional.of(cargoExistente));
        when(cargoCasaRepository.save(any(CargoCasaEntity.class))).thenAnswer(inv -> inv.getArgument(0));
        when(cargoCasaRepository.sumMontoPendientePorCasa(any(), any(), any())).thenReturn(new BigDecimal("100.00"));

        CargoCasaResponseDTO response = cargoCasaService.actualizarCargo(cargoId, updateRequest, TENANT_ID, USUARIO_ID);

        assertThat(response.fechaEmision()).isEqualTo(nuevaEmision);
        assertThat(response.fechaVencimiento()).isEqualTo(nuevaEmision.plusDays(1));
        verify(morosidadService).aplicarRecargosMorosidad(TENANT_ID, USUARIO_ID);
    }

    @Test
    @DisplayName("cancelarCargo: Si el cargo ya fue pagado con Mercado Pago/SPEI, bonifica automáticamente el monto al saldo a favor de la casa")
    void cancelarCargo_PagadoConMercadoPago_BonificaMontoASaldoAFavor() {
        UUID cargoId = UUID.randomUUID();
        UUID pagoId = UUID.randomUUID();

        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 1")
                .estatus(EstatusCasa.ACTIVA)
                .saldoAFavor(BigDecimal.ZERO)
                .totalAdeudo(BigDecimal.ZERO)
                .build();

        CargoCasaEntity cargoPagado = CargoCasaEntity.builder()
                .id(cargoId)
                .tenantId(TENANT_ID)
                .casa(casa)
                .tipoCargo(TipoCargo.MULTA)
                .concepto("Multa Porton")
                .montoOriginal(new BigDecimal("100.00"))
                .montoTotal(new BigDecimal("100.00"))
                .montoPagado(new BigDecimal("100.00"))
                .montoPendiente(BigDecimal.ZERO)
                .estatus(EstatusCargo.PAGADO)
                .build();

        com.gotremi.modules.condominio.entity.PagoEntity pagoAprobado = com.gotremi.modules.condominio.entity.PagoEntity.builder()
                .id(pagoId)
                .tenantId(TENANT_ID)
                .casa(casa)
                .folioTransaccion("PAG-20261124-AD42E984")
                .metodoPago(com.gotremi.modules.condominio.enums.MetodoPago.MERCADO_PAGO)
                .estatusPago(com.gotremi.modules.condominio.enums.EstatusPago.APROBADO)
                .montoTotal(new BigDecimal("100.00"))
                .build();

        com.gotremi.modules.condominio.entity.PagoDetalleCargoEntity detalle = com.gotremi.modules.condominio.entity.PagoDetalleCargoEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .pago(pagoAprobado)
                .cargoCasa(cargoPagado)
                .montoAplicado(new BigDecimal("100.00"))
                .build();

        when(cargoCasaRepository.findByTenantIdAndId(TENANT_ID, cargoId)).thenReturn(Optional.of(cargoPagado));
        when(pagoDetalleCargoRepository.findDetallesPagosAprobadosPorCargos(TENANT_ID, List.of(cargoId)))
                .thenReturn(List.of(detalle));
        when(saldoMovimientoRepository.existsByTenantIdAndCargoCasaIdAndPagoIdAndTipoMovimientoAndEsReversadoFalse(
                TENANT_ID, cargoId, pagoId, com.gotremi.modules.condominio.enums.TipoMovimientoSaldo.ABONO))
                .thenReturn(false);

        cargoCasaService.cancelarCargo(cargoId, TENANT_ID, USUARIO_ID, "Error en asignación de multa");

        assertThat(cargoPagado.getEstatus()).isEqualTo(EstatusCargo.CANCELADO);
        assertThat(casa.getSaldoAFavor()).isEqualByComparingTo(new BigDecimal("100.00"));
        verify(saldoMovimientoRepository).save(any());
    }

    @Test
    @DisplayName("cancelarCargo: Aunque existan múltiples desgloses históricos de pago para el mismo cargo, topa el reintegro estrictamente a cargo.getMontoPagado()")
    void cancelarCargo_ConMultiplesDesglosesHistoricos_TopaReintegroAMontoPagadoReal() {
        UUID cargoId = UUID.randomUUID();
        UUID pagoId1 = UUID.randomUUID();
        UUID pagoId2 = UUID.randomUUID();

        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 1")
                .estatus(EstatusCasa.ACTIVA)
                .saldoAFavor(BigDecimal.ZERO)
                .totalAdeudo(BigDecimal.ZERO)
                .build();

        CargoCasaEntity cargoPagado = CargoCasaEntity.builder()
                .id(cargoId)
                .tenantId(TENANT_ID)
                .casa(casa)
                .tipoCargo(TipoCargo.MULTA)
                .concepto("Multa Porton")
                .montoOriginal(new BigDecimal("100.00"))
                .montoTotal(new BigDecimal("100.00"))
                .montoPagado(new BigDecimal("100.00"))
                .montoPendiente(BigDecimal.ZERO)
                .estatus(EstatusCargo.PAGADO)
                .build();

        com.gotremi.modules.condominio.entity.PagoEntity pago1 = com.gotremi.modules.condominio.entity.PagoEntity.builder()
                .id(pagoId1)
                .tenantId(TENANT_ID)
                .casa(casa)
                .folioTransaccion("PAG-20261022-11612559")
                .metodoPago(com.gotremi.modules.condominio.enums.MetodoPago.MERCADO_PAGO)
                .estatusPago(com.gotremi.modules.condominio.enums.EstatusPago.APROBADO)
                .montoTotal(new BigDecimal("100.00"))
                .build();

        com.gotremi.modules.condominio.entity.PagoEntity pago2 = com.gotremi.modules.condominio.entity.PagoEntity.builder()
                .id(pagoId2)
                .tenantId(TENANT_ID)
                .casa(casa)
                .folioTransaccion("PAG-20261022-96988AF5")
                .metodoPago(com.gotremi.modules.condominio.enums.MetodoPago.MERCADO_PAGO)
                .estatusPago(com.gotremi.modules.condominio.enums.EstatusPago.APROBADO)
                .montoTotal(new BigDecimal("100.00"))
                .build();

        com.gotremi.modules.condominio.entity.PagoDetalleCargoEntity det1 = com.gotremi.modules.condominio.entity.PagoDetalleCargoEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .pago(pago1)
                .cargoCasa(cargoPagado)
                .montoAplicado(new BigDecimal("100.00"))
                .build();

        com.gotremi.modules.condominio.entity.PagoDetalleCargoEntity det2 = com.gotremi.modules.condominio.entity.PagoDetalleCargoEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .pago(pago2)
                .cargoCasa(cargoPagado)
                .montoAplicado(new BigDecimal("100.00"))
                .build();

        when(cargoCasaRepository.findByTenantIdAndId(TENANT_ID, cargoId)).thenReturn(Optional.of(cargoPagado));
        when(pagoDetalleCargoRepository.findDetallesPagosAprobadosPorCargos(TENANT_ID, List.of(cargoId)))
                .thenReturn(List.of(det1, det2));

        cargoCasaService.cancelarCargo(cargoId, TENANT_ID, USUARIO_ID, "Cancelación de cargo con doble intento de checkout");

        // Debe abonar únicamente 100.00 (lo que realmente pagó el cargo), jamás 200.00
        assertThat(casa.getSaldoAFavor()).isEqualByComparingTo(new BigDecimal("100.00"));
    }

    @Test
    @DisplayName("listarCargosPaginado: Busca por folio de pago y enriquece DTO con pagoId, folioPago y metodoPago")
    void listarCargosPaginado_ConBusquedaPorFolio_EnriqueceDatosDePago() {
        UUID cargoId = UUID.randomUUID();
        UUID pagoId = UUID.randomUUID();
        String folio = "PAG-20261124-AD42E984";

        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 1")
                .build();

        CargoCasaEntity cargoPagado = CargoCasaEntity.builder()
                .id(cargoId)
                .tenantId(TENANT_ID)
                .casa(casa)
                .tipoCargo(TipoCargo.MULTA)
                .concepto("Multa Porton")
                .montoOriginal(new BigDecimal("100.00"))
                .montoTotal(new BigDecimal("100.00"))
                .montoPagado(new BigDecimal("100.00"))
                .montoPendiente(BigDecimal.ZERO)
                .estatus(EstatusCargo.PAGADO)
                .build();

        com.gotremi.modules.condominio.entity.PagoEntity pago = com.gotremi.modules.condominio.entity.PagoEntity.builder()
                .id(pagoId)
                .tenantId(TENANT_ID)
                .casa(casa)
                .folioTransaccion(folio)
                .metodoPago(com.gotremi.modules.condominio.enums.MetodoPago.MERCADO_PAGO)
                .estatusPago(com.gotremi.modules.condominio.enums.EstatusPago.APROBADO)
                .build();

        com.gotremi.modules.condominio.entity.PagoDetalleCargoEntity detalle = com.gotremi.modules.condominio.entity.PagoDetalleCargoEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .pago(pago)
                .cargoCasa(cargoPagado)
                .montoAplicado(new BigDecimal("100.00"))
                .build();

        when(cargoCasaRepository.findWithFiltersAndSearch(eq(TENANT_ID), any(), any(), any(), any(), any(), eq(folio), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(cargoPagado)));
        when(pagoDetalleCargoRepository.findDetallesPagosAprobadosPorCargos(TENANT_ID, List.of(cargoId)))
                .thenReturn(List.of(detalle));

        var resultado = cargoCasaService.listarCargosPaginado(TENANT_ID, null, null, null, null, null, folio, Pageable.unpaged());

        assertThat(resultado.getContent()).hasSize(1);
        CargoCasaResponseDTO dto = resultado.getContent().get(0);
        assertThat(dto.pagoId()).isEqualTo(pagoId);
        assertThat(dto.folioPago()).isEqualTo(folio);
        assertThat(dto.metodoPago()).isEqualTo(com.gotremi.modules.condominio.enums.MetodoPago.MERCADO_PAGO);
    }

    @Test
    @DisplayName("emitirCargoIndividual: Bloquea creación directa de MULTA sin idReferencia con COND-CARG-007")
    void emitirCargoIndividual_MultaDirectaSinReferencia_LanzaCondCarg007() {
        UUID conceptoId = UUID.randomUUID();
        CatalogoConceptoEntity conceptoMulta = CatalogoConceptoEntity.builder()
                .id(conceptoId)
                .tenantId(TENANT_ID)
                .clave("MULTA_PORTON")
                .nombre("Multa Portón")
                .tipoCargo(TipoCargo.MULTA)
                .montoBase(new BigDecimal("200.00"))
                .esMontoEditable(false)
                .diasParaVencimiento(5)
                .activo(true)
                .build();

        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 1")
                .saldoAFavor(BigDecimal.ZERO)
                .build();

        CargoCasaRequestDTO request = new CargoCasaRequestDTO(
                CASA_ID,
                conceptoId,
                null,
                null, // Sin expediente en módulo de multas
                "Multa Porton",
                2026,
                12,
                null,
                BigDecimal.ZERO,
                LocalDate.now(),
                LocalDate.now().plusDays(5)
        );

        when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
        when(catalogoConceptoRepository.findByTenantIdAndId(TENANT_ID, conceptoId)).thenReturn(Optional.of(conceptoMulta));

        assertThatThrownBy(() -> cargoCasaService.emitirCargoIndividual(request, TENANT_ID, USUARIO_ID))
                .isInstanceOf(CondominioException.class)
                .hasFieldOrPropertyWithValue("errorCode", CondominioErrorCode.ERR_CARGO_MULTA_REQUIERE_MODULO_MULTAS);
    }

    @Test
    @DisplayName("emitirCargoIndividual: Sincroniza multa a PAGADA si se amortiza totalmente con saldo a favor")
    void emitirCargoIndividual_MultaPagadaConSaldoAFavor_SincronizaEstatusMulta() {
        UUID multaId = UUID.randomUUID();
        CasaEntity casa = CasaEntity.builder()
                .id(CASA_ID)
                .tenantId(TENANT_ID)
                .numeroIdentificador("Casa 1")
                .estatus(EstatusCasa.ACTIVA)
                .saldoAFavor(new BigDecimal("500.00"))
                .totalAdeudo(BigDecimal.ZERO)
                .build();

        MultaEntity multa = MultaEntity.builder()
                .id(multaId)
                .tenantId(TENANT_ID)
                .casa(casa)
                .estatus(EstatusMulta.PENDIENTE_PAGO)
                .build();

        CargoCasaRequestDTO request = new CargoCasaRequestDTO(
                CASA_ID,
                null,
                TipoCargo.MULTA,
                multaId,
                "Sanción / Multa [MULTA_PORTON]: Portón abierto",
                2026,
                12,
                new BigDecimal("200.00"),
                BigDecimal.ZERO,
                LocalDate.now(),
                LocalDate.now().plusDays(5)
        );

        when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
        when(cargoCasaRepository.save(any(CargoCasaEntity.class))).thenAnswer(inv -> {
            CargoCasaEntity c = inv.getArgument(0);
            if (c.getId() == null) c.setId(UUID.randomUUID());
            return c;
        });
        when(multaRepository.findByTenantIdAndId(TENANT_ID, multaId)).thenReturn(Optional.of(multa));

        CargoCasaResponseDTO response = cargoCasaService.emitirCargoIndividual(request, TENANT_ID, USUARIO_ID);

        assertThat(response.estatus()).isEqualTo(EstatusCargo.PAGADO);
        assertThat(multa.getEstatus()).isEqualTo(EstatusMulta.PAGADA);
        verify(multaRepository).save(multa);
    }
}
