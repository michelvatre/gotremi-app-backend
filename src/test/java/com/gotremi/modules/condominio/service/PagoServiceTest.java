package com.gotremi.modules.condominio.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gotremi.core.notification.service.NotificationService;
import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.entity.*;
import com.gotremi.modules.condominio.enums.*;
import com.gotremi.modules.condominio.repository.*;
import com.gotremi.modules.condominio.service.impl.PagoServiceImpl;
import org.junit.jupiter.api.BeforeEach;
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
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PagoServiceTest {

    @Mock
    private PagoRepository pagoRepository;

    @Mock
    private PagoDetalleCargoRepository pagoDetalleCargoRepository;

    @Mock
    private PasarelaPagoConfigRepository pasarelaConfigRepository;

    @Mock
    private CasaRepository casaRepository;

    @Mock
    private CargoCasaRepository cargoCasaRepository;

    @Mock
    private SaldoCasaMovimientoRepository saldoMovimientoRepository;

    @Mock
    private MovimientoCajaCondominioRepository movimientoCajaRepository;

    @Mock
    private SaldoCasaService saldoCasaService;

    @Mock
    private NotificationService notificationService;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private com.gotremi.core.pdf.service.PdfGeneratorService pdfGeneratorService;

    @Mock
    private UsuarioCasaRepository usuarioCasaRepository;

    @InjectMocks
    private PagoServiceImpl pagoService;

    private final String tenantId = "tenant-condo-1";
    private final UUID usuarioId = UUID.randomUUID();
    private CasaEntity casaEntity;
    private PasarelaPagoConfigEntity pasarelaConfig;

    @BeforeEach
    void setUp() {
        casaEntity = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .numeroIdentificador("A-101")
                .tipoUnidad(TipoUnidad.CASA)
                .saldoAFavor(BigDecimal.ZERO)
                .totalAdeudo(BigDecimal.valueOf(1500))
                .estatus(EstatusCasa.ACTIVA)
                .build();

        pasarelaConfig = PasarelaPagoConfigEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .proveedor("MERCADO_PAGO")
                .publicKey("TEST-pk-123456")
                .accessToken("TEST-at-654321")
                .moneda("MXN")
                .modoPruebas(true)
                .activo(true)
                .build();
    }

    @Test
    @DisplayName("Debe crear preferencia Checkout Pro exitosamente con cargos seleccionados")
    void testCrearPreferenciaCheckoutPro() {
        CargoCasaEntity cargo = CargoCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .tipoCargo(TipoCargo.MTTO)
                .concepto("Mantenimiento Septiembre")
                .montoTotal(BigDecimal.valueOf(1500))
                .montoPagado(BigDecimal.ZERO)
                .montoPendiente(BigDecimal.valueOf(1500))
                .fechaEmision(LocalDate.now())
                .fechaVencimiento(LocalDate.now().plusDays(10))
                .estatus(EstatusCargo.PENDIENTE)
                .build();

        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId())).thenReturn(Optional.of(casaEntity));
        when(pasarelaConfigRepository.findByTenantIdAndProveedor(tenantId, "MERCADO_PAGO")).thenReturn(Optional.of(pasarelaConfig));
        when(cargoCasaRepository.findByTenantIdAndId(tenantId, cargo.getId())).thenReturn(Optional.of(cargo));
        when(pagoRepository.save(any(PagoEntity.class))).thenAnswer(invocation -> {
            PagoEntity p = invocation.getArgument(0);
            p.setId(UUID.randomUUID());
            return p;
        });

        CrearPreferenciaPagoRequestDTO request = CrearPreferenciaPagoRequestDTO.builder()
                .casaId(casaEntity.getId())
                .tipoOperacion(TipoOperacionPago.PAGO_CARGOS)
                .cargoIds(List.of(cargo.getId()))
                .descripcion("Pago mantenimiento A-101")
                .build();

        PreferenciaPagoResponseDTO response = pagoService.crearPreferenciaCheckoutPro(request, tenantId, usuarioId, true);
        assertNotNull(response.getInitPointUrl());
        assertEquals(BigDecimal.valueOf(1500), response.getMontoTotal());
        verify(pagoRepository, times(1)).save(any(PagoEntity.class));
        verify(pagoDetalleCargoRepository, times(1)).save(any(PagoDetalleCargoEntity.class));
    }

    @Test
    @DisplayName("Debe registrar pago offline por transferencia SPEI en estatus PENDIENTE_CONCILIACION")
    void testRegistrarPagoOfflineSPEI() {
        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId())).thenReturn(Optional.of(casaEntity));
        when(usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                eq(tenantId), eq(usuarioId), eq(casaEntity.getId()), anyCollection()))
                .thenReturn(true);
        when(pagoRepository.save(any(PagoEntity.class))).thenAnswer(invocation -> {
            PagoEntity p = invocation.getArgument(0);
            p.setId(UUID.randomUUID());
            p.setCreatedAt(OffsetDateTime.now());
            return p;
        });

        PagoOfflineRequestDTO request = PagoOfflineRequestDTO.builder()
                .casaId(casaEntity.getId())
                .metodoPago(MetodoPago.TRANSFERENCIA_SPEI)
                .tipoOperacion(TipoOperacionPago.RECARGA_SALDO_A_FAVOR)
                .montoTotal(BigDecimal.valueOf(2000))
                .bancoOrigen("BBVA")
                .cuentaBancariaDestino("STP-123456789")
                .claveRastreoSpei("SPEI-99887766")
                .comprobanteUrl("https://pub-r2.dev/voucher-spei.jpg")
                .build();

        PagoResponseDTO response = pagoService.registrarPagoOffline(request, tenantId, usuarioId, false);

        assertNotNull(response);
        assertEquals(EstatusPago.PENDIENTE_CONCILIACION, response.getEstatusPago());
        assertEquals(BigDecimal.valueOf(2000), response.getMontoTotal());
        assertEquals(MetodoPago.TRANSFERENCIA_SPEI, response.getMetodoPago());
        assertEquals("https://pub-r2.dev/voucher-spei.jpg", response.getComprobanteUrl());
    }

    @Test
    @DisplayName("Debe conciliar pago manualmente aprobando y amortizando cargos")
    void testConciliarPagoManualAprobado() {
        UUID pagoId = UUID.randomUUID();
        CargoCasaEntity cargo = CargoCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .tipoCargo(TipoCargo.MTTO)
                .concepto("Mantenimiento Octubre")
                .montoTotal(BigDecimal.valueOf(1000))
                .montoPagado(BigDecimal.ZERO)
                .montoPendiente(BigDecimal.valueOf(1000))
                .estatus(EstatusCargo.PENDIENTE)
                .build();

        PagoEntity pago = PagoEntity.builder()
                .id(pagoId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .usuarioPagaId(usuarioId)
                .folioTransaccion("PAG-20260927-ABC12345")
                .metodoPago(MetodoPago.TRANSFERENCIA_SPEI)
                .tipoOperacion(TipoOperacionPago.PAGO_CARGOS)
                .montoTotal(BigDecimal.valueOf(1200)) // 1000 para cargo y 200 remanente a saldo
                .estatusPago(EstatusPago.PENDIENTE_CONCILIACION)
                .build();

        PagoDetalleCargoEntity det = PagoDetalleCargoEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .pago(pago)
                .cargoCasa(cargo)
                .montoAplicado(BigDecimal.valueOf(1000))
                .build();

        when(pagoRepository.findByTenantIdAndId(tenantId, pagoId)).thenReturn(Optional.of(pago));
        when(pagoDetalleCargoRepository.findByTenantIdAndPagoId(tenantId, pagoId)).thenReturn(List.of(det));
        when(pagoRepository.save(any(PagoEntity.class))).thenAnswer(i -> i.getArgument(0));

        ConciliacionManualRequestDTO request = new ConciliacionManualRequestDTO(true, null);

        PagoResponseDTO response = pagoService.conciliarPagoManual(pagoId, request, tenantId, usuarioId);

        assertNotNull(response);
        assertEquals(EstatusPago.APROBADO, response.getEstatusPago());
        assertEquals(EstatusCargo.PAGADO, cargo.getEstatus());
        assertEquals(BigDecimal.valueOf(1000), cargo.getMontoPagado());
        assertEquals(BigDecimal.ZERO, cargo.getMontoPendiente());

        // Verificar que el remanente de 200 fue abonado a saldo
        verify(saldoCasaService, times(1)).abonarSaldoAFavor(any(), eq(tenantId), eq(usuarioId));
        // Verificar ingreso en caja
        verify(movimientoCajaRepository, times(1)).save(any(MovimientoCajaCondominioEntity.class));
    }

    @Test
    @DisplayName("Debe generar comprobante de pago en PDF exitosamente")
    void testGenerarPdfComprobantePago() {
        UUID pagoId = UUID.randomUUID();
        PagoEntity pago = PagoEntity.builder()
                .id(pagoId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .usuarioPagaId(usuarioId)
                .folioTransaccion("PAG-20260929-TEST1234")
                .metodoPago(MetodoPago.MERCADO_PAGO)
                .tipoOperacion(TipoOperacionPago.PAGO_CARGOS)
                .montoTotal(BigDecimal.valueOf(1500))
                .estatusPago(EstatusPago.APROBADO)
                .fechaOperacion(OffsetDateTime.now())
                .fechaConciliacion(OffsetDateTime.now())
                .build();

        byte[] fakePdf = "%PDF-1.4 Fake Payment Receipt".getBytes();

        when(pagoRepository.findByTenantIdAndId(tenantId, pagoId)).thenReturn(Optional.of(pago));
        when(pagoDetalleCargoRepository.findByTenantIdAndPagoId(tenantId, pagoId)).thenReturn(List.of());
        when(pdfGeneratorService.generatePdfFromTemplate(eq("pdf/comprobante_pago"), any())).thenReturn(fakePdf);

        byte[] result = pagoService.generarPdfComprobantePago(pagoId, tenantId, usuarioId, false);

        assertNotNull(result);
        assertArrayEquals(fakePdf, result);
        verify(pdfGeneratorService, times(1)).generatePdfFromTemplate(eq("pdf/comprobante_pago"), any());
    }

    @Test
    @DisplayName("Debe validar que verificarYConciliarConPasarela retorne directo si el pago ya fue aprobado")
    void testVerificarYConciliarPagoYaAprobado() {
        UUID pagoId = UUID.randomUUID();
        PagoEntity pago = PagoEntity.builder()
                .id(pagoId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .usuarioPagaId(usuarioId)
                .folioTransaccion("FOLIO-APPROVED-1")
                .metodoPago(MetodoPago.MERCADO_PAGO)
                .estatusPago(EstatusPago.APROBADO)
                .montoTotal(BigDecimal.valueOf(1500))
                .build();

        when(pagoRepository.findByTenantIdAndId(tenantId, pagoId)).thenReturn(Optional.of(pago));
        when(pagoDetalleCargoRepository.findByTenantIdAndPagoId(tenantId, pagoId)).thenReturn(List.of());

        PagoResponseDTO response = pagoService.verificarYConciliarConPasarela(pagoId, tenantId, usuarioId);

        assertNotNull(response);
        assertEquals(EstatusPago.APROBADO, response.getEstatusPago());
        verify(pasarelaConfigRepository, never()).findByTenantIdAndProveedorIgnoreCase(any(), any());
    }

    @Test
    @DisplayName("Debe verificar que reconciliador retorne 0 si no hay pagos pendientes")
    void testReconciliarPagosPendientesSinResultados() {
        when(pagoRepository.findByEstatusPagoAndMetodoPagoAndCreatedAtBetween(any(), any(), any(), any()))
                .thenReturn(List.of());

        int reconciliados = pagoService.reconciliarPagosPendientesPasarela();

        assertEquals(0, reconciliados);
    }

    @Test
    @DisplayName("Debe crear preferencia Checkout Pro con comisión cuando la pasarela está configurada como TRASLADA_RESIDENTE")
    void testCrearPreferenciaCheckoutPro_TrasladaResidente() {
        pasarelaConfig.setModoCobroComision(ModoCobroComision.TRASLADA_RESIDENTE);
        pasarelaConfig.setComisionPorcentaje(new BigDecimal("3.49"));
        pasarelaConfig.setComisionFija(new BigDecimal("4.00"));
        pasarelaConfig.setComisionIvaPorcentaje(new BigDecimal("16.00"));

        CargoCasaEntity cargo = CargoCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .tipoCargo(TipoCargo.MTTO)
                .concepto("Mantenimiento Octubre")
                .montoTotal(BigDecimal.valueOf(1000))
                .montoPagado(BigDecimal.ZERO)
                .montoPendiente(BigDecimal.valueOf(1000))
                .fechaEmision(LocalDate.now())
                .fechaVencimiento(LocalDate.now().plusDays(10))
                .estatus(EstatusCargo.PENDIENTE)
                .build();

        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId())).thenReturn(Optional.of(casaEntity));
        when(pasarelaConfigRepository.findByTenantIdAndProveedor(tenantId, "MERCADO_PAGO")).thenReturn(Optional.of(pasarelaConfig));
        when(cargoCasaRepository.findByTenantIdAndId(tenantId, cargo.getId())).thenReturn(Optional.of(cargo));
        when(pagoRepository.save(any(PagoEntity.class))).thenAnswer(invocation -> {
            PagoEntity p = invocation.getArgument(0);
            p.setId(UUID.randomUUID());
            return p;
        });

        CrearPreferenciaPagoRequestDTO request = CrearPreferenciaPagoRequestDTO.builder()
                .casaId(casaEntity.getId())
                .tipoOperacion(TipoOperacionPago.PAGO_CARGOS)
                .cargoIds(List.of(cargo.getId()))
                .build();

        PreferenciaPagoResponseDTO response = pagoService.crearPreferenciaCheckoutPro(request, tenantId, usuarioId, true);

        assertNotNull(response);
        assertEquals(new BigDecimal("1000.00"), response.getMontoSubtotal().setScale(2));
        // Subtotal = 1000, base = (1000 * 0.0349) + 4 = 34.90 + 4 = 38.90
        // iva = 38.90 * 0.16 = 6.224 -> 6.22
        // comision = 38.90 + 6.22 = 45.12
        assertEquals(new BigDecimal("45.12"), response.getMontoComision());
        assertEquals(new BigDecimal("1045.12"), response.getMontoTotal());
        assertEquals(ModoCobroComision.TRASLADA_RESIDENTE, response.getModoCobroComision());
    }

    @Test
    @DisplayName("Debe crear preferencia Checkout Pro para pago general de todos los cargos pendientes cuando no se envían cargoIds")
    void testCrearPreferenciaCheckoutPro_PagoGeneralTodosLosCargos() {
        CargoCasaEntity cargo1 = CargoCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .tipoCargo(TipoCargo.MTTO)
                .concepto("Mantenimiento Septiembre")
                .montoTotal(BigDecimal.valueOf(800))
                .montoPagado(BigDecimal.ZERO)
                .montoPendiente(BigDecimal.valueOf(800))
                .fechaEmision(LocalDate.now().minusMonths(1))
                .fechaVencimiento(LocalDate.now().minusDays(5))
                .estatus(EstatusCargo.VENCIDO)
                .build();

        CargoCasaEntity cargo2 = CargoCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .tipoCargo(TipoCargo.AGUA)
                .concepto("Consumo Agua Bimestre")
                .montoTotal(BigDecimal.valueOf(350))
                .montoPagado(BigDecimal.ZERO)
                .montoPendiente(BigDecimal.valueOf(350))
                .fechaEmision(LocalDate.now())
                .fechaVencimiento(LocalDate.now().plusDays(10))
                .estatus(EstatusCargo.PENDIENTE)
                .build();

        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId())).thenReturn(Optional.of(casaEntity));
        when(pasarelaConfigRepository.findByTenantIdAndProveedor(tenantId, "MERCADO_PAGO")).thenReturn(Optional.of(pasarelaConfig));
        when(cargoCasaRepository.findCargosPendientesPorCasaOrdenados(eq(tenantId), eq(casaEntity.getId()), any()))
                .thenReturn(List.of(cargo1, cargo2));
        when(pagoRepository.save(any(PagoEntity.class))).thenAnswer(invocation -> {
            PagoEntity p = invocation.getArgument(0);
            p.setId(UUID.randomUUID());
            return p;
        });

        CrearPreferenciaPagoRequestDTO request = CrearPreferenciaPagoRequestDTO.builder()
                .casaId(casaEntity.getId())
                .tipoOperacion(TipoOperacionPago.PAGO_CARGOS)
                .cargoIds(null)
                .build();

        PreferenciaPagoResponseDTO response = pagoService.crearPreferenciaCheckoutPro(request, tenantId, usuarioId, true);

        assertNotNull(response);
        assertEquals(new BigDecimal("1150.00"), response.getMontoSubtotal().setScale(2));
        assertEquals(BigDecimal.ZERO, response.getMontoComision());
        assertEquals(new BigDecimal("1150.00"), response.getMontoTotal().setScale(2));
        verify(pagoDetalleCargoRepository, times(2)).save(any(PagoDetalleCargoEntity.class));
    }

    @Test
    @DisplayName("Listar mis pagos: Éxito con casas auto-detectadas del residente en sesión")
    void testListarMisPagos_Exito_ConCasaAutoDetectada() {
        UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .usuarioId(usuarioId)
                .casa(casaEntity)
                .estatusAprobacion(EstatusAprobacion.APROBADO_ADMIN)
                .esFavorita(true)
                .build();

        Page<UsuarioCasaEntity> pageVinculaciones = new PageImpl<>(List.of(vinculacion));
        when(usuarioCasaRepository.findByTenantIdAndUsuarioIdAndEstatusIn(eq(tenantId), eq(usuarioId), anyCollection(), any(Pageable.class)))
                .thenReturn(pageVinculaciones);

        PagoEntity pago = PagoEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .usuarioPagaId(usuarioId)
                .folioTransaccion("PAG-20261022-TEST01")
                .metodoPago(MetodoPago.MERCADO_PAGO)
                .tipoOperacion(TipoOperacionPago.PAGO_CARGOS)
                .montoSubtotal(new BigDecimal("1000.00"))
                .montoComision(BigDecimal.ZERO)
                .montoTotal(new BigDecimal("1000.00"))
                .estatusPago(EstatusPago.APROBADO)
                .fechaOperacion(OffsetDateTime.now())
                .build();

        Page<PagoEntity> pagePagos = new PageImpl<>(List.of(pago));
        when(pagoRepository.findByTenantIdAndCasaIdInWithFilters(eq(tenantId), eq(List.of(casaEntity.getId())), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(pagePagos);
        when(pagoDetalleCargoRepository.findByTenantIdAndPagoId(eq(tenantId), eq(pago.getId())))
                .thenReturn(List.of());

        Page<PagoResponseDTO> result = pagoService.listarMisPagos(usuarioId, null, null, tenantId, PageRequest.of(0, 10));

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals(pago.getId(), result.getContent().getFirst().getId());
        assertEquals("PAG-20261022-TEST01", result.getContent().getFirst().getFolioTransaccion());
        verify(usuarioCasaRepository, times(1)).findByTenantIdAndUsuarioIdAndEstatusIn(eq(tenantId), eq(usuarioId), anyCollection(), any(Pageable.class));
        verify(pagoRepository, times(1)).findByTenantIdAndCasaIdInWithFilters(eq(tenantId), eq(List.of(casaEntity.getId())), isNull(), isNull(), isNull(), isNull(), any(Pageable.class));
    }

    @Test
    @DisplayName("Listar mis pagos: Éxito multi-casa incluye todas las casas del residente autenticado")
    void testListarMisPagos_Exito_MultiCasa() {
        CasaEntity segundaCasa = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .numeroIdentificador("Casa 42")
                .calleManzana("Av Central")
                .totalAdeudo(BigDecimal.ZERO)
                .saldoAFavor(BigDecimal.ZERO)
                .build();

        UsuarioCasaEntity vinc1 = UsuarioCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .usuarioId(usuarioId)
                .casa(casaEntity)
                .estatusAprobacion(EstatusAprobacion.APROBADO_ADMIN)
                .esFavorita(true)
                .build();

        UsuarioCasaEntity vinc2 = UsuarioCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .usuarioId(usuarioId)
                .casa(segundaCasa)
                .estatusAprobacion(EstatusAprobacion.APROBADO_DUENO)
                .esFavorita(false)
                .build();

        when(usuarioCasaRepository.findByTenantIdAndUsuarioIdAndEstatusIn(eq(tenantId), eq(usuarioId), anyCollection(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(vinc1, vinc2)));

        List<UUID> expectedCasas = List.of(casaEntity.getId(), segundaCasa.getId());
        when(pagoRepository.findByTenantIdAndCasaIdInWithFilters(eq(tenantId), eq(expectedCasas), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        Page<PagoResponseDTO> result = pagoService.listarMisPagos(usuarioId, null, null, tenantId, PageRequest.of(0, 10));

        assertNotNull(result);
        verify(pagoRepository, times(1)).findByTenantIdAndCasaIdInWithFilters(
                eq(tenantId), eq(expectedCasas), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)
        );
    }

    @Test
    @DisplayName("Listar mis pagos: Éxito con búsqueda por texto libre (search)")
    void testListarMisPagos_Exito_ConBusquedaSearch() {
        UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .usuarioId(usuarioId)
                .casa(casaEntity)
                .estatusAprobacion(EstatusAprobacion.APROBADO_ADMIN)
                .esFavorita(true)
                .build();

        when(usuarioCasaRepository.findByTenantIdAndUsuarioIdAndEstatusIn(eq(tenantId), eq(usuarioId), anyCollection(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(vinculacion)));

        when(pagoRepository.findByTenantIdAndCasaIdInWithFilters(
                eq(tenantId), eq(List.of(casaEntity.getId())), isNull(), isNull(), isNull(), eq("PAG-TEST"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        Page<PagoResponseDTO> result = pagoService.listarMisPagos(
                usuarioId, null, null, null, null, "  PAG-TEST  ", tenantId, PageRequest.of(0, 10)
        );

        assertNotNull(result);
        verify(pagoRepository, times(1)).findByTenantIdAndCasaIdInWithFilters(
                eq(tenantId), eq(List.of(casaEntity.getId())), isNull(), isNull(), isNull(), eq("PAG-TEST"), any(Pageable.class)
        );
    }

    @Test
    @DisplayName("Listar pagos (admin): Éxito con búsqueda por texto libre (search)")
    void testListarPagos_Exito_ConBusquedaSearch() {
        when(pagoRepository.findWithFilters(
                eq(tenantId), isNull(), isNull(), isNull(), isNull(), eq("SPEI123"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        Page<PagoResponseDTO> result = pagoService.listarPagos(
                null, null, null, null, "SPEI123", tenantId, PageRequest.of(0, 10)
        );

        assertNotNull(result);
        verify(pagoRepository, times(1)).findWithFilters(
                eq(tenantId), isNull(), isNull(), isNull(), isNull(), eq("SPEI123"), any(Pageable.class)
        );
    }

    @Test
    @DisplayName("Listar mis pagos: Éxito con casa específica válida")
    void testListarMisPagos_Exito_ConCasaEspecifica() {
        when(usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(eq(tenantId), eq(usuarioId), eq(casaEntity.getId()), anyCollection()))
                .thenReturn(true);

        PagoEntity pago = PagoEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .usuarioPagaId(usuarioId)
                .folioTransaccion("PAG-20261022-TEST02")
                .metodoPago(MetodoPago.TRANSFERENCIA_SPEI)
                .tipoOperacion(TipoOperacionPago.PAGO_CARGOS)
                .montoTotal(new BigDecimal("500.00"))
                .estatusPago(EstatusPago.PENDIENTE_CONCILIACION)
                .build();

        when(pagoRepository.findWithFilters(eq(tenantId), eq(casaEntity.getId()), eq(EstatusPago.PENDIENTE_CONCILIACION), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(pago)));
        when(pagoDetalleCargoRepository.findByTenantIdAndPagoId(eq(tenantId), eq(pago.getId())))
                .thenReturn(List.of());

        Page<PagoResponseDTO> result = pagoService.listarMisPagos(usuarioId, casaEntity.getId(), EstatusPago.PENDIENTE_CONCILIACION, tenantId, PageRequest.of(0, 10));

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        assertEquals(EstatusPago.PENDIENTE_CONCILIACION, result.getContent().getFirst().getEstatusPago());
        verify(pagoRepository, times(1)).findWithFilters(eq(tenantId), eq(casaEntity.getId()), eq(EstatusPago.PENDIENTE_CONCILIACION), isNull(), isNull(), isNull(), any(Pageable.class));
    }

    @Test
    @DisplayName("Listar mis pagos: Filtro de fechas mismo día (cubre de 00:00:00 a 23:59:59)")
    void testListarMisPagos_Exito_ConFiltroFechasMismoDia() {
        UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .usuarioId(usuarioId)
                .casa(casaEntity)
                .estatusAprobacion(EstatusAprobacion.APROBADO_ADMIN)
                .esFavorita(true)
                .build();

        when(usuarioCasaRepository.findByTenantIdAndUsuarioIdAndEstatusIn(eq(tenantId), eq(usuarioId), anyCollection(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(vinculacion)));

        LocalDate mismoDia = LocalDate.of(2026, 10, 22);

        when(pagoRepository.findByTenantIdAndCasaIdInWithFilters(eq(tenantId), eq(List.of(casaEntity.getId())), isNull(), any(OffsetDateTime.class), any(OffsetDateTime.class), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        Page<PagoResponseDTO> result = pagoService.listarMisPagos(usuarioId, null, null, mismoDia, mismoDia, tenantId, PageRequest.of(0, 10));

        assertNotNull(result);
        assertEquals(0, result.getTotalElements());
        verify(pagoRepository, times(1)).findByTenantIdAndCasaIdInWithFilters(
                eq(tenantId),
                eq(List.of(casaEntity.getId())),
                isNull(),
                argThat(desde -> desde != null && desde.getHour() == 0 && desde.getMinute() == 0),
                argThat(hasta -> hasta != null && hasta.getHour() == 23 && hasta.getMinute() == 59),
                isNull(),
                any(Pageable.class)
        );
    }

    @Test
    @DisplayName("Listar mis pagos: Falla cuando el usuario no tiene ninguna casa vinculada")
    void testListarMisPagos_Error_SinVinculacion() {
        when(usuarioCasaRepository.findByTenantIdAndUsuarioIdAndEstatusIn(eq(tenantId), eq(usuarioId), anyCollection(), any(Pageable.class)))
                .thenReturn(Page.empty());

        CondominioException ex = assertThrows(CondominioException.class, () ->
                pagoService.listarMisPagos(usuarioId, null, null, tenantId, PageRequest.of(0, 10))
        );

        assertEquals(CondominioErrorCode.ERR_VINC_NOT_FOUND, ex.getErrorCode());
    }

    @Test
    @DisplayName("Listar mis pagos: Falla cuando la casa solicitada no pertenece al residente")
    void testListarMisPagos_Error_CasaNoPerteneceAlUsuario() {
        UUID otraCasaId = UUID.randomUUID();
        when(usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(eq(tenantId), eq(usuarioId), eq(otraCasaId), anyCollection()))
                .thenReturn(false);

        CondominioException ex = assertThrows(CondominioException.class, () ->
                pagoService.listarMisPagos(usuarioId, otraCasaId, null, tenantId, PageRequest.of(0, 10))
        );

        assertEquals(CondominioErrorCode.ERR_VINC_NOT_FOUND, ex.getErrorCode());
    }

    @Test
    @DisplayName("Checkout Pro: Cancela pagos previos en estatus INICIADO de la misma casa (Pilar 1)")
    void testCrearPreferenciaCheckoutPro_CancelaPagosIniciadosPrevios() {
        PagoEntity previo = PagoEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .folioTransaccion("PAG-PREV-001")
                .metodoPago(MetodoPago.MERCADO_PAGO)
                .estatusPago(EstatusPago.INICIADO)
                .build();

        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId())).thenReturn(Optional.of(casaEntity));
        when(pasarelaConfigRepository.findByTenantIdAndEsPredeterminadaTrueAndActivoTrue(tenantId)).thenReturn(Optional.of(pasarelaConfig));
        when(pagoRepository.findByTenantIdAndCasaIdAndEstatusPago(tenantId, casaEntity.getId(), EstatusPago.INICIADO))
                .thenReturn(List.of(previo));
        when(pagoRepository.save(any(PagoEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CrearPreferenciaPagoRequestDTO request = CrearPreferenciaPagoRequestDTO.builder()
                .casaId(casaEntity.getId())
                .tipoOperacion(TipoOperacionPago.RECARGA_SALDO_A_FAVOR)
                .monto(new BigDecimal("500.00"))
                .build();

        PreferenciaPagoResponseDTO response = pagoService.crearPreferenciaCheckoutPro(request, tenantId, usuarioId, true);

        assertNotNull(response);
        assertEquals(EstatusPago.CANCELADO, previo.getEstatusPago());
        assertEquals("Reemplazado por nueva sesión de pago", previo.getMotivoRechazo());
        verify(pagoRepository, atLeast(2)).save(any(PagoEntity.class));
    }

    @Test
    @DisplayName("Reconciliador: Cancela automáticamente pagos huérfanos que superaron 48 horas (Pilar 2)")
    void testReconciliarPagosPendientesPasarela_CancelaPagosExpiradosMas48Horas() {
        PagoEntity huerfanoViejo = PagoEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .folioTransaccion("PAG-OLD-001")
                .metodoPago(MetodoPago.MERCADO_PAGO)
                .estatusPago(EstatusPago.INICIADO)
                .createdAt(OffsetDateTime.now().minusHours(50))
                .build();

        when(pagoRepository.findByEstatusPagoAndMetodoPagoAndCreatedAtBefore(eq(EstatusPago.INICIADO), eq(MetodoPago.MERCADO_PAGO), any(OffsetDateTime.class)))
                .thenReturn(List.of(huerfanoViejo));
        when(pagoRepository.findByEstatusPagoAndMetodoPagoAndCreatedAtBetween(eq(EstatusPago.INICIADO), eq(MetodoPago.MERCADO_PAGO), any(OffsetDateTime.class), any(OffsetDateTime.class)))
                .thenReturn(List.of());

        int reconciliados = pagoService.reconciliarPagosPendientesPasarela();

        assertEquals(0, reconciliados);
        assertEquals(EstatusPago.CANCELADO, huerfanoViejo.getEstatusPago());
        assertEquals("Sesión de checkout expirada (>48h)", huerfanoViejo.getMotivoRechazo());
        verify(pagoRepository, times(1)).save(huerfanoViejo);
    }

    @Test
    @DisplayName("KPIs de Pagos: Calcula indicadores agregados globales en una sola consulta")
    void testObtenerKpisPagos_Exitoso() {
        PagoKpiResponseDTO expectedKpis = new PagoKpiResponseDTO(
                new BigDecimal("48500.00"),
                32L,
                new BigDecimal("3900.00"),
                3L,
                new BigDecimal("31200.00"),
                21L,
                new BigDecimal("1500.00"),
                2L,
                37L
        );

        when(pagoRepository.calcularKpisPagos(eq(tenantId), eq(casaEntity.getId()), any(), any()))
                .thenReturn(expectedKpis);

        PagoKpiResponseDTO result = pagoService.obtenerKpisPagos(
                tenantId,
                casaEntity.getId(),
                LocalDate.of(2026, 10, 1),
                LocalDate.of(2026, 10, 31)
        );

        assertNotNull(result);
        assertEquals(new BigDecimal("48500.00"), result.totalRecaudado());
        assertEquals(32L, result.countAprobados());
        assertEquals(new BigDecimal("3900.00"), result.totalPorConciliar());
        assertEquals(3L, result.countPorConciliar());
        assertEquals(new BigDecimal("31200.00"), result.totalMercadoPago());
        assertEquals(21L, result.countMercadoPago());
        assertEquals(new BigDecimal("1500.00"), result.totalRechazado());
        assertEquals(2L, result.countRechazados());
        assertEquals(37L, result.totalTransacciones());
    }

    @Test
    @DisplayName("KPIs de Pagos: Retorna valores en cero (nunca null) cuando no existen registros")
    void testObtenerKpisPagos_SinRegistros_RetornaCeros() {
        when(pagoRepository.calcularKpisPagos(eq(tenantId), isNull(), isNull(), isNull()))
                .thenReturn(null);

        PagoKpiResponseDTO result = pagoService.obtenerKpisPagos(tenantId, null, null, null);

        assertNotNull(result);
        assertEquals(BigDecimal.ZERO, result.totalRecaudado());
        assertEquals(0L, result.countAprobados());
        assertEquals(BigDecimal.ZERO, result.totalPorConciliar());
        assertEquals(0L, result.countPorConciliar());
        assertEquals(BigDecimal.ZERO, result.totalMercadoPago());
        assertEquals(0L, result.countMercadoPago());
        assertEquals(BigDecimal.ZERO, result.totalRechazado());
        assertEquals(0L, result.countRechazados());
        assertEquals(0L, result.totalTransacciones());
    }

    @Test
    @DisplayName("Listar pagos (admin): Soporta filtros avanzados de metodoPago y tipoOperacion")
    void testListarPagos_ConMetodoPagoYTipoOperacion() {
        when(pagoRepository.findWithAdvancedFilters(
                eq(tenantId),
                eq(casaEntity.getId()),
                eq(EstatusPago.APROBADO),
                eq(MetodoPago.MERCADO_PAGO),
                eq(TipoOperacionPago.PAGO_CARGOS),
                isNull(),
                isNull(),
                eq("Multa"),
                any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        Page<PagoResponseDTO> result = pagoService.listarPagos(
                casaEntity.getId(),
                EstatusPago.APROBADO,
                MetodoPago.MERCADO_PAGO,
                TipoOperacionPago.PAGO_CARGOS,
                null,
                null,
                "  Multa  ",
                tenantId,
                PageRequest.of(0, 10)
        );

        assertNotNull(result);
        verify(pagoRepository, times(1)).findWithAdvancedFilters(
                eq(tenantId),
                eq(casaEntity.getId()),
                eq(EstatusPago.APROBADO),
                eq(MetodoPago.MERCADO_PAGO),
                eq(TipoOperacionPago.PAGO_CARGOS),
                isNull(),
                isNull(),
                eq("Multa"),
                any(Pageable.class)
        );
    }

    @Test
    @DisplayName("Debe permitir a admin registrar EFECTIVO_ADMIN sin comprobanteUrl y conciliar automáticamente")
    void testRegistrarPagoOfflineEfectivoAdminSinComprobante() {
        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId())).thenReturn(Optional.of(casaEntity));
        when(pagoRepository.save(any(PagoEntity.class))).thenAnswer(invocation -> {
            PagoEntity p = invocation.getArgument(0);
            if (p.getId() == null) p.setId(UUID.randomUUID());
            if (p.getCreatedAt() == null) p.setCreatedAt(OffsetDateTime.now());
            return p;
        });

        PagoOfflineRequestDTO request = PagoOfflineRequestDTO.builder()
                .casaId(casaEntity.getId())
                .metodoPago(MetodoPago.EFECTIVO_ADMIN)
                .tipoOperacion(TipoOperacionPago.RECARGA_SALDO_A_FAVOR)
                .montoTotal(BigDecimal.valueOf(500))
                .comprobanteUrl(null)
                .build();

        PagoResponseDTO response = pagoService.registrarPagoOffline(request, tenantId, usuarioId, true);

        assertNotNull(response);
        assertEquals(EstatusPago.APROBADO, response.getEstatusPago());
        assertEquals(MetodoPago.EFECTIVO_ADMIN, response.getMetodoPago());
        assertNull(response.getComprobanteUrl());
        verify(saldoCasaService, times(1)).abonarSaldoAFavor(any(), eq(tenantId), eq(usuarioId));
        verify(movimientoCajaRepository, times(1)).save(any(MovimientoCajaCondominioEntity.class));
    }

    @Test
    @DisplayName("Debe bloquear EFECTIVO_ADMIN cuando quien solicita no tiene permiso de administrador")
    void testRegistrarPagoOfflineEfectivoAdminBloqueadoParaResidente() {
        PagoOfflineRequestDTO request = PagoOfflineRequestDTO.builder()
                .casaId(casaEntity.getId())
                .metodoPago(MetodoPago.EFECTIVO_ADMIN)
                .tipoOperacion(TipoOperacionPago.PAGO_CARGOS)
                .montoTotal(BigDecimal.valueOf(500))
                .build();

        CondominioException ex = assertThrows(CondominioException.class, () ->
                pagoService.registrarPagoOffline(request, tenantId, usuarioId, false));

        assertEquals(CondominioErrorCode.ERR_PAGO_NO_AUTORIZADO, ex.getErrorCode());
        verify(pagoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Debe exigir comprobanteUrl para TRANSFERENCIA_SPEI y DEPOSITO_VENTANILLA")
    void testRegistrarPagoOfflineSpeiSinComprobanteFalla() {
        PagoOfflineRequestDTO request = PagoOfflineRequestDTO.builder()
                .casaId(casaEntity.getId())
                .metodoPago(MetodoPago.TRANSFERENCIA_SPEI)
                .tipoOperacion(TipoOperacionPago.PAGO_CARGOS)
                .montoTotal(BigDecimal.valueOf(1000))
                .comprobanteUrl("   ")
                .build();

        CondominioException ex = assertThrows(CondominioException.class, () ->
                pagoService.registrarPagoOffline(request, tenantId, usuarioId, true));

        assertEquals(CondominioErrorCode.ERR_PAGO_COMPROBANTE_REQUERIDO, ex.getErrorCode());
        verify(pagoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Debe bloquear pago offline si un cargoId indicado pertenece a otra vivienda")
    void testRegistrarPagoOfflineCargoDeOtraCasaFalla() {
        CasaEntity otraCasa = CasaEntity.builder().id(UUID.randomUUID()).tenantId(tenantId).build();
        UUID cargoAjenoId = UUID.randomUUID();
        CargoCasaEntity cargoAjeno = CargoCasaEntity.builder()
                .id(cargoAjenoId)
                .tenantId(tenantId)
                .casa(otraCasa)
                .montoPendiente(BigDecimal.valueOf(200))
                .build();

        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId())).thenReturn(Optional.of(casaEntity));
        when(pagoRepository.save(any(PagoEntity.class))).thenAnswer(i -> {
            PagoEntity p = i.getArgument(0);
            p.setId(UUID.randomUUID());
            return p;
        });
        when(cargoCasaRepository.findByTenantIdAndId(tenantId, cargoAjenoId)).thenReturn(Optional.of(cargoAjeno));

        PagoOfflineRequestDTO request = PagoOfflineRequestDTO.builder()
                .casaId(casaEntity.getId())
                .metodoPago(MetodoPago.EFECTIVO_ADMIN)
                .tipoOperacion(TipoOperacionPago.PAGO_CARGOS)
                .cargoIds(List.of(cargoAjenoId))
                .montoTotal(BigDecimal.valueOf(200))
                .build();

        CondominioException ex = assertThrows(CondominioException.class, () ->
                pagoService.registrarPagoOffline(request, tenantId, usuarioId, true));

        assertEquals(CondominioErrorCode.ERR_PAGO_CARGO_NO_PERTENECE_CASA, ex.getErrorCode());
    }

    @Test
    @DisplayName("Fail-closed: debe rechazar webhook de Mercado Pago sin x-signature o x-request-id antes de consultar pasarelas")
    void testProcesarWebhookSinCabecerasFirmaRechazado() {
        java.util.Map<String, String> queryParams = java.util.Map.of("data.id", "987654321");

        pagoService.procesarWebhookMercadoPago(tenantId, null, "req-1", queryParams, null);
        pagoService.procesarWebhookMercadoPago(tenantId, "ts=1,v1=abc", "   ", queryParams, null);

        verifyNoInteractions(pasarelaConfigRepository);
        verify(pagoRepository, never()).save(any());
    }

    @Test
    @DisplayName("BOLA-PAGO-01: residente ajeno no puede consultar detalle, descargar PDF, verificar pasarela ni crear checkout para otra casa")
    void testBolaPagoAjenoBloqueado() {
        UUID pagoId = UUID.randomUUID();
        UUID otroUsuarioId = UUID.randomUUID();
        PagoEntity pagoAjeno = PagoEntity.builder()
                .id(pagoId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .usuarioPagaId(usuarioId)
                .folioTransaccion("PAG-AJENO-001")
                .metodoPago(MetodoPago.TRANSFERENCIA_SPEI)
                .estatusPago(EstatusPago.APROBADO)
                .montoTotal(BigDecimal.valueOf(1200))
                .build();

        when(pagoRepository.findByTenantIdAndId(tenantId, pagoId)).thenReturn(Optional.of(pagoAjeno));
        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId())).thenReturn(Optional.of(casaEntity));
        when(usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                eq(tenantId), eq(otroUsuarioId), eq(casaEntity.getId()), anyCollection()))
                .thenReturn(false);

        CondominioException exDetalle = assertThrows(CondominioException.class,
                () -> pagoService.obtenerPagoPorId(pagoId, tenantId, otroUsuarioId, false));
        assertEquals(CondominioErrorCode.ERR_PAGO_NO_AUTORIZADO, exDetalle.getErrorCode());

        CondominioException exPdf = assertThrows(CondominioException.class,
                () -> pagoService.generarPdfComprobantePago(pagoId, tenantId, otroUsuarioId, false));
        assertEquals(CondominioErrorCode.ERR_PAGO_NO_AUTORIZADO, exPdf.getErrorCode());

        CondominioException exVerify = assertThrows(CondominioException.class,
                () -> pagoService.verificarYConciliarConPasarela(pagoId, tenantId, otroUsuarioId, false));
        assertEquals(CondominioErrorCode.ERR_PAGO_NO_AUTORIZADO, exVerify.getErrorCode());

        CrearPreferenciaPagoRequestDTO checkoutReq = CrearPreferenciaPagoRequestDTO.builder()
                .casaId(casaEntity.getId())
                .tipoOperacion(TipoOperacionPago.RECARGA_SALDO_A_FAVOR)
                .monto(BigDecimal.valueOf(500))
                .build();
        CondominioException exCheckout = assertThrows(CondominioException.class,
                () -> pagoService.crearPreferenciaCheckoutPro(checkoutReq, tenantId, otroUsuarioId, false));
        assertEquals(CondominioErrorCode.ERR_PAGO_NO_AUTORIZADO, exCheckout.getErrorCode());

        verifyNoInteractions(pdfGeneratorService, pasarelaConfigRepository);
    }

    @Test
    @DisplayName("BOLA-PAGO-01: dueño, co-residente aprobado y admin sí pueden consultar el detalle del pago")
    void testAccesoPagoPermitidoParaDuenoCoResidenteYAdmin() {
        UUID pagoId = UUID.randomUUID();
        UUID coResidenteId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        PagoEntity pago = PagoEntity.builder()
                .id(pagoId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .usuarioPagaId(usuarioId)
                .folioTransaccion("PAG-OK-001")
                .metodoPago(MetodoPago.MERCADO_PAGO)
                .estatusPago(EstatusPago.APROBADO)
                .montoTotal(BigDecimal.valueOf(900))
                .build();

        when(pagoRepository.findByTenantIdAndId(tenantId, pagoId)).thenReturn(Optional.of(pago));
        when(pagoDetalleCargoRepository.findByTenantIdAndPagoId(tenantId, pagoId)).thenReturn(List.of());
        when(usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                eq(tenantId), eq(coResidenteId), eq(casaEntity.getId()), anyCollection()))
                .thenReturn(true);

        assertEquals(pagoId, pagoService.obtenerPagoPorId(pagoId, tenantId, usuarioId, false).getId());
        assertEquals(pagoId, pagoService.obtenerPagoPorId(pagoId, tenantId, coResidenteId, false).getId());
        assertEquals(pagoId, pagoService.obtenerPagoPorId(pagoId, tenantId, adminId, true).getId());
    }

    @Test
    @DisplayName("PDF comprobante: incluye desglose histórico de comisión pasarela y convierte fechas UTC a America/Mexico_City")
    @SuppressWarnings("unchecked")
    void testGenerarPdfComprobantePago_ConYSinComisionYZonaHoraria() {
        UUID pagoConComisionId = UUID.randomUUID();
        PagoEntity pagoConComision = PagoEntity.builder()
                .id(pagoConComisionId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .usuarioPagaId(usuarioId)
                .folioTransaccion("PAG-20261230-COM01")
                .metodoPago(MetodoPago.MERCADO_PAGO)
                .tipoOperacion(TipoOperacionPago.PAGO_CARGOS)
                .estatusPago(EstatusPago.APROBADO)
                .fechaOperacion(OffsetDateTime.parse("2026-12-31T04:00:00Z"))
                .fechaConciliacion(OffsetDateTime.parse("2026-12-31T04:08:00Z"))
                .montoSubtotal(new BigDecimal("300.00"))
                .montoComision(new BigDecimal("16.79"))
                .montoTotal(new BigDecimal("316.79"))
                .build();

        UUID pagoSinComisionId = UUID.randomUUID();
        PagoEntity pagoSinComision = PagoEntity.builder()
                .id(pagoSinComisionId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .usuarioPagaId(usuarioId)
                .folioTransaccion("PAG-20261230-NOCOM")
                .metodoPago(MetodoPago.MERCADO_PAGO)
                .tipoOperacion(TipoOperacionPago.PAGO_CARGOS)
                .estatusPago(EstatusPago.APROBADO)
                .fechaOperacion(OffsetDateTime.parse("2026-12-31T04:00:00Z"))
                .montoSubtotal(new BigDecimal("300.00"))
                .montoComision(BigDecimal.ZERO)
                .montoTotal(new BigDecimal("300.00"))
                .build();

        when(pagoRepository.findByTenantIdAndId(tenantId, pagoConComisionId)).thenReturn(Optional.of(pagoConComision));
        when(pagoRepository.findByTenantIdAndId(tenantId, pagoSinComisionId)).thenReturn(Optional.of(pagoSinComision));
        when(pagoDetalleCargoRepository.findByTenantIdAndPagoId(eq(tenantId), any())).thenReturn(List.of());
        when(cargoCasaRepository.sumMontoPendientePorCasa(eq(tenantId), eq(casaEntity.getId()), anyCollection()))
                .thenReturn(BigDecimal.ZERO);
        when(pdfGeneratorService.generatePdfFromTemplate(eq("pdf/comprobante_pago"), anyMap()))
                .thenReturn("%PDF-1.4".getBytes());

        byte[] pdfCon = pagoService.generarPdfComprobantePago(pagoConComisionId, tenantId, usuarioId, true);
        byte[] pdfSin = pagoService.generarPdfComprobantePago(pagoSinComisionId, tenantId, usuarioId, true);

        assertNotNull(pdfCon);
        assertNotNull(pdfSin);

        org.mockito.ArgumentCaptor<java.util.Map<String, Object>> varsCaptor =
                org.mockito.ArgumentCaptor.forClass(java.util.Map.class);
        verify(pdfGeneratorService, times(2)).generatePdfFromTemplate(eq("pdf/comprobante_pago"), varsCaptor.capture());

        java.util.Map<String, Object> varsCon = varsCaptor.getAllValues().get(0);
        assertEquals(new BigDecimal("300.00"), varsCon.get("montoSubtotal"));
        assertEquals(new BigDecimal("16.79"), varsCon.get("montoComision"));
        assertEquals(Boolean.TRUE, varsCon.get("tieneComision"));
        assertEquals(new BigDecimal("316.79"), varsCon.get("montoTotal"));
        assertEquals("30/12/2026 22:08", varsCon.get("fechaConciliacion"));
        assertEquals("30/12/2026 22:00", varsCon.get("fechaOperacion"));

        java.util.Map<String, Object> varsSin = varsCaptor.getAllValues().get(1);
        assertEquals(Boolean.FALSE, varsSin.get("tieneComision"));
        assertEquals(BigDecimal.ZERO, varsSin.get("montoComision"));
    }
}
