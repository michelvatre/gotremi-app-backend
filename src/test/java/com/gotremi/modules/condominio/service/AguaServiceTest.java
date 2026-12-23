package com.gotremi.modules.condominio.service;

import com.gotremi.core.storage.dto.FileDownloadDTO;
import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.entity.*;
import com.gotremi.modules.condominio.enums.EstatusAprobacion;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.EstatusLecturaAgua;
import com.gotremi.modules.condominio.enums.ModoCalculoTarifaAgua;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.enums.TipoUnidad;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.*;
import com.gotremi.modules.condominio.service.impl.AguaServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import org.mockito.ArgumentMatchers;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AguaServiceTest {

    @Mock
    private TarifaAguaConfigRepository tarifaRepository;

    @Mock
    private MacroMedidorLecturaRepository macroRepository;

    @Mock
    private LecturaAguaRepository lecturaRepository;

    @Mock
    private CasaRepository casaRepository;

    @Mock
    private CargoCasaService cargoCasaService;

    @Mock
    private CargoCasaRepository cargoCasaRepository;

    @Mock
    private UsuarioCasaRepository usuarioCasaRepository;

    @Mock
    private com.gotremi.core.pdf.service.PdfGeneratorService pdfGeneratorService;

    @Mock
    private com.gotremi.core.storage.service.FileStorageService fileStorageService;

    @InjectMocks
    private AguaServiceImpl aguaService;

    private final String tenantId = "tenant-condo-1";
    private final UUID usuarioId = UUID.randomUUID();
    private CasaEntity casaEntity;
    private TarifaAguaConfigEntity tarifaEntity;

    @BeforeEach
    void setUp() {
        casaEntity = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .numeroIdentificador("B-202")
                .tipoUnidad(TipoUnidad.CASA)
                .saldoAFavor(BigDecimal.ZERO)
                .totalAdeudo(BigDecimal.ZERO)
                .estatus(EstatusCasa.ACTIVA)
                .build();

        tarifaEntity = TarifaAguaConfigEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .nombreTarifa("Tarifa Residencial 2026")
                .precioM3Base(BigDecimal.valueOf(15.00))
                .cuotaFijaMantenimiento(BigDecimal.valueOf(50.00))
                .precioM3Excedente(BigDecimal.valueOf(25.00))
                .limiteM3Base(BigDecimal.valueOf(20.00))
                .activo(true)
                .build();
    }

    @Test
    @DisplayName("Debe crear la tarifa de agua exitosamente")
    void testCrearTarifa() {
        TarifaAguaDTO dto = TarifaAguaDTO.builder()
                .nombreTarifa("Tarifa Verano")
                .precioM3Base(BigDecimal.valueOf(18.00))
                .cuotaFijaMantenimiento(BigDecimal.valueOf(60.00))
                .precioM3Excedente(BigDecimal.valueOf(30.00))
                .limiteM3Base(BigDecimal.valueOf(25.00))
                .activo(true)
                .build();

        when(tarifaRepository.findByTenantIdAndActivoTrue(tenantId)).thenReturn(Optional.of(tarifaEntity));
        when(tarifaRepository.save(any(TarifaAguaConfigEntity.class))).thenAnswer(i -> i.getArgument(0));

        TarifaAguaDTO result = aguaService.crearTarifa(dto, tenantId, usuarioId);

        assertNotNull(result);
        assertEquals("Tarifa Verano", result.getNombreTarifa());
        assertEquals(BigDecimal.valueOf(18.00), result.getPrecioM3Base());
        verify(tarifaRepository, atLeastOnce()).save(any(TarifaAguaConfigEntity.class));
    }

    @Test
    @DisplayName("Debe registrar macro-medidor y calcular costo promedio")
    void testRegistrarMacroMedidor() {
        MacroLecturaRequestDTO request = MacroLecturaRequestDTO.builder()
                .periodoAnio(2026)
                .periodoMes(9)
                .fechaLectura(LocalDate.now())
                .lecturaAnteriorM3(BigDecimal.valueOf(1000))
                .lecturaActualM3(BigDecimal.valueOf(1500)) // 500 m3 consumo
                .montoReciboOficial(BigDecimal.valueOf(7500)) // 7500 / 500 = 15.00 / m3
                .fotoMacroMedidorUrl("https://r2.gotremi.com/macro-sept.jpg")
                .build();

        when(lecturaRepository.sumConsumoM3PorPeriodo(tenantId, 2026, 9)).thenReturn(BigDecimal.valueOf(450));
        when(macroRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 9)).thenReturn(Optional.empty());
        when(macroRepository.save(any(MacroMedidorLecturaEntity.class))).thenAnswer(i -> {
            MacroMedidorLecturaEntity e = i.getArgument(0);
            e.setId(UUID.randomUUID());
            e.setCreatedAt(OffsetDateTime.now());
            return e;
        });

        MacroLecturaResponseDTO response = aguaService.registrarMacroMedidor(request, tenantId, usuarioId);

        assertNotNull(response);
        assertEquals(BigDecimal.valueOf(500), response.getConsumoTotalM3());
        assertEquals(new BigDecimal("15.0000"), response.getCostoPromedioM3());
        assertEquals(BigDecimal.valueOf(450), response.getSumaConsumoCasasM3());
        assertEquals(BigDecimal.valueOf(50), response.getDiferenciaM3Fuga()); // 500 - 450 = 50 m3 fuga
    }

    @Test
    @DisplayName("Debe registrar lectura individual en BORRADOR y calcular consumo sin emitir cargo de inmediato")
    void testRegistrarLecturaIndividual() {
        LecturaAguaIndividualRequestDTO request = LecturaAguaIndividualRequestDTO.builder()
                .casaId(casaEntity.getId())
                .periodoAnio(2026)
                .periodoMes(9)
                .fechaLectura(LocalDate.now())
                .lecturaAnteriorM3(BigDecimal.valueOf(100))
                .lecturaActualM3(BigDecimal.valueOf(125)) // 25 m3 consumo (20 base + 5 excedente)
                .fotoMedidorUrl("https://r2.gotremi.com/medidor-b202.jpg")
                .build();

        // Cálculo esperado:
        // 20 m3 * $15 = $300
        // 5 m3 * $25 = $125
        // Cuota fija = $50
        // Total = $475.00

        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId())).thenReturn(Optional.of(casaEntity));
        when(lecturaRepository.findByTenantIdAndCasaIdAndPeriodoAnioAndPeriodoMes(tenantId, casaEntity.getId(), 2026, 9))
                .thenReturn(Optional.empty());
        when(tarifaRepository.findByTenantIdAndActivoTrue(tenantId)).thenReturn(Optional.of(tarifaEntity));
        when(macroRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 9)).thenReturn(Optional.empty());
        when(lecturaRepository.save(any(LecturaAguaEntity.class))).thenAnswer(i -> {
            LecturaAguaEntity l = i.getArgument(0);
            l.setId(UUID.randomUUID());
            l.setCreatedAt(OffsetDateTime.now());
            return l;
        });

        LecturaAguaResponseDTO response = aguaService.registrarLecturaIndividual(request, tenantId, usuarioId);

        assertNotNull(response);
        assertEquals(BigDecimal.valueOf(25), response.getConsumoM3());
        assertEquals(new BigDecimal("425.00"), response.getSubtotalConsumo());
        assertEquals(BigDecimal.valueOf(50.00), response.getCuotaFija());
        assertEquals(new BigDecimal("475.00"), response.getMontoTotal());
        assertEquals(com.gotremi.modules.condominio.enums.EstatusLecturaAgua.BORRADOR, response.getEstatus());
        assertNull(response.getCargoCasaId());
        verify(cargoCasaService, never()).emitirCargoIndividual(any(), any(), any());
    }

    @Test
    @DisplayName("Debe obtener resumen de auditoria del periodo de agua")
    void testObtenerResumenPeriodo() {
        when(casaRepository.countByTenantIdAndEstatus(tenantId, EstatusCasa.ACTIVA)).thenReturn(10L);
        when(lecturaRepository.countByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 9)).thenReturn(10L);
        when(lecturaRepository.countByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(tenantId, 2026, 9, com.gotremi.modules.condominio.enums.EstatusLecturaAgua.BORRADOR)).thenReturn(10L);
        when(lecturaRepository.countByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(tenantId, 2026, 9, com.gotremi.modules.condominio.enums.EstatusLecturaAgua.APROBADA)).thenReturn(0L);

        PeriodoAguaResumenDTO resumen = aguaService.obtenerResumenPeriodo(2026, 9, tenantId);

        assertNotNull(resumen);
        assertEquals(10L, resumen.getTotalCasasCondominio());
        assertEquals(10L, resumen.getTotalLecturasCapturadas());
        assertEquals(10L, resumen.getLecturasEnBorrador());
        assertEquals(0L, resumen.getLecturasAprobadas());
        assertEquals(0L, resumen.getCasasPendientesCaptura());
        assertEquals("COMPLETO_LISTO_PARA_APROBAR", resumen.getEstatusPeriodo());
    }

    @Test
    @DisplayName("Debe aprobar masivamente lecturas de agua y emitir los cargos a las casas")
    void testAprobarPeriodoLecturas() {
        AprobacionLecturasPeriodoRequestDTO request = new AprobacionLecturasPeriodoRequestDTO(
                2026,
                9,
                15,
                LocalDate.now(),
                false
        );

        LecturaAguaEntity lecturaBorrador = LecturaAguaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .tarifa(tarifaEntity)
                .periodoAnio(2026)
                .periodoMes(9)
                .fechaLectura(LocalDate.now())
                .consumoM3(BigDecimal.valueOf(25))
                .montoTotal(BigDecimal.valueOf(475.00))
                .estatus(com.gotremi.modules.condominio.enums.EstatusLecturaAgua.BORRADOR)
                .build();

        when(casaRepository.countByTenantIdAndEstatus(tenantId, EstatusCasa.ACTIVA)).thenReturn(1L);
        when(lecturaRepository.countByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 9)).thenReturn(1L);
        when(lecturaRepository.findByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatusWithCasa(
                tenantId, 2026, 9, com.gotremi.modules.condominio.enums.EstatusLecturaAgua.BORRADOR))
                .thenReturn(List.of(lecturaBorrador));

        CargoCasaEntity mockEntity = CargoCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .tipoCargo(TipoCargo.AGUA)
                .idReferencia(lecturaBorrador.getId())
                .montoTotal(BigDecimal.valueOf(475.00))
                .build();
        CargoCasaResponseDTO mockCargoResponse = CargoCasaResponseDTO.fromEntity(mockEntity);
        when(cargoCasaService.emitirCargoIndividual(any(), eq(tenantId), eq(usuarioId)))
                .thenReturn(mockCargoResponse);

        AprobacionLecturasPeriodoResponseDTO response = aguaService.aprobarPeriodoLecturas(request, tenantId, usuarioId);

        assertNotNull(response);
        assertEquals(1, response.getTotalLecturasAprobadas());
        assertEquals(0, new BigDecimal("475.00").compareTo(response.getMontoTotalFacturado()));
        assertEquals(com.gotremi.modules.condominio.enums.EstatusLecturaAgua.APROBADA, lecturaBorrador.getEstatus());
        assertEquals(usuarioId, lecturaBorrador.getAprobadoPor());
        assertNotNull(lecturaBorrador.getFechaAprobacion());
        verify(cargoCasaService, times(1)).emitirCargoIndividual(any(), eq(tenantId), eq(usuarioId));
    }

    @Test
    @DisplayName("Debe lanzar excepción si la lectura actual es menor a la anterior")
    void testLecturaMenorLanzaExcepcion() {
        LecturaAguaIndividualRequestDTO request = LecturaAguaIndividualRequestDTO.builder()
                .casaId(casaEntity.getId())
                .periodoAnio(2026)
                .periodoMes(9)
                .fechaLectura(LocalDate.now())
                .lecturaAnteriorM3(BigDecimal.valueOf(200))
                .lecturaActualM3(BigDecimal.valueOf(180)) // Menor
                .fotoMedidorUrl("https://r2.gotremi.com/medidor-error.jpg")
                .build();

        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId())).thenReturn(Optional.of(casaEntity));
        when(lecturaRepository.findByTenantIdAndCasaIdAndPeriodoAnioAndPeriodoMes(tenantId, casaEntity.getId(), 2026, 9))
                .thenReturn(Optional.empty());

        assertThrows(CondominioException.class, () -> aguaService.registrarLecturaIndividual(request, tenantId, usuarioId));
    }

    @Test
    @DisplayName("Debe generar PDF del recibo de agua estilo CEA exitosamente")
    void testGenerarPdfReciboAgua() {
        UUID lecturaId = UUID.randomUUID();
        LecturaAguaEntity lectura = LecturaAguaEntity.builder()
                .id(lecturaId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .tarifa(tarifaEntity)
                .periodoAnio(2026)
                .periodoMes(9)
                .fechaLectura(LocalDate.now())
                .lecturaAnteriorM3(BigDecimal.valueOf(100.00))
                .lecturaActualM3(BigDecimal.valueOf(115.50))
                .consumoM3(BigDecimal.valueOf(15.50))
                .subtotalConsumo(BigDecimal.valueOf(232.50))
                .cuotaFija(BigDecimal.valueOf(50.00))
                .montoTotal(BigDecimal.valueOf(282.50))
                .createdAt(OffsetDateTime.now())
                .build();

        byte[] fakePdf = "%PDF-1.4 Fake CEA Water Bill".getBytes();

        when(lecturaRepository.findByTenantIdAndId(tenantId, lecturaId)).thenReturn(Optional.of(lectura));
        when(cargoCasaRepository.findByTenantIdAndTipoCargoAndIdReferencia(tenantId, TipoCargo.AGUA, lecturaId))
                .thenReturn(Optional.empty());
        when(lecturaRepository.findHistorialComparativoAnualHastaPeriodo(tenantId, casaEntity.getId(), 2025, 2026, 9))
                .thenReturn(List.of(lectura));
        when(pdfGeneratorService.generatePdfFromTemplate(eq("pdf/recibo_agua_cea"), any())).thenReturn(fakePdf);

        byte[] result = aguaService.generarPdfReciboAgua(lecturaId, tenantId);

        assertNotNull(result);
        assertArrayEquals(fakePdf, result);
        verify(pdfGeneratorService, times(1)).generatePdfFromTemplate(eq("pdf/recibo_agua_cea"), any());
    }

    @Test
    @DisplayName("Debe eliminar macro-medidor y borrar sus fotos de Storage R2")
    void testEliminarMacroMedidor_EliminaFotosStorage() {
        UUID macroId = UUID.randomUUID();
        MacroMedidorLecturaEntity macro = MacroMedidorLecturaEntity.builder()
                .id(macroId)
                .tenantId(tenantId)
                .periodoAnio(2026)
                .periodoMes(9)
                .fechaLectura(LocalDate.now())
                .lecturaAnteriorM3(BigDecimal.valueOf(100))
                .lecturaActualM3(BigDecimal.valueOf(150))
                .consumoTotalM3(BigDecimal.valueOf(50))
                .montoReciboOficial(BigDecimal.valueOf(1000))
                .costoPromedioM3(BigDecimal.valueOf(20))
                .fotoMacroMedidorUrl("https://r2.gotremi.com/macro-foto.jpg")
                .fotoReciboOficialUrl("https://r2.gotremi.com/macro-recibo.jpg")
                .build();

        when(macroRepository.findByTenantIdAndId(tenantId, macroId)).thenReturn(Optional.of(macro));
        when(lecturaRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 9, org.springframework.data.domain.Pageable.unpaged()))
                .thenReturn(org.springframework.data.domain.Page.empty());

        aguaService.eliminarMacroMedidor(macroId, tenantId, usuarioId);

        verify(fileStorageService, times(1)).deleteFileByUrl(eq("https://r2.gotremi.com/macro-foto.jpg"), eq(true), eq(tenantId), any(), any());
        verify(fileStorageService, times(1)).deleteFileByUrl(eq("https://r2.gotremi.com/macro-recibo.jpg"), eq(true), eq(tenantId), any(), any());
        verify(macroRepository, times(1)).delete(macro);
    }

    @Test
    @DisplayName("Debe eliminar lectura individual y borrar foto del medidor de Storage R2")
    void testEliminarLecturaIndividual_EliminaFotoStorage() {
        UUID lecturaId = UUID.randomUUID();
        LecturaAguaEntity lectura = LecturaAguaEntity.builder()
                .id(lecturaId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .periodoAnio(2026)
                .periodoMes(9)
                .fotoMedidorUrl("https://r2.gotremi.com/casa-b202.jpg")
                .build();

        when(lecturaRepository.findByTenantIdAndId(tenantId, lecturaId)).thenReturn(Optional.of(lectura));
        when(cargoCasaRepository.findByTenantIdAndTipoCargoAndIdReferencia(tenantId, TipoCargo.AGUA, lecturaId))
                .thenReturn(Optional.empty());

        aguaService.eliminarLecturaIndividual(lecturaId, tenantId, usuarioId);

        verify(fileStorageService, times(1)).deleteFileByUrl(eq("https://r2.gotremi.com/casa-b202.jpg"), eq(true), eq(tenantId), any(), any());
        verify(lecturaRepository, times(1)).delete(lectura);
    }

    @Test
    @DisplayName("Debe calcular tarifa PERDIDA_SUBSIDIO con Alcantarillado y Saneamiento (boleta real 14.18 m3 -> $550.56)")
    void testRegistrarLectura_PerdidaSubsidio_ExcedeLimite() {
        TarifaAguaConfigEntity tarifaReal = TarifaAguaConfigEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .nombreTarifa("Tarifa Real Boleta 2026")
                .precioM3Base(new BigDecimal("26.95"))
                .precioM3Excedente(new BigDecimal("33.86"))
                .limiteM3Base(new BigDecimal("10.00"))
                .cuotaAlcantarillado(new BigDecimal("32.33"))
                .cuotaSaneamiento(new BigDecimal("38.10"))
                .cuotaFijaMantenimiento(BigDecimal.ZERO)
                .modoCalculo(ModoCalculoTarifaAgua.PERDIDA_SUBSIDIO)
                .activo(true)
                .build();

        LecturaAguaIndividualRequestDTO request = LecturaAguaIndividualRequestDTO.builder()
                .casaId(casaEntity.getId())
                .periodoAnio(2026)
                .periodoMes(12)
                .fechaLectura(LocalDate.now())
                .lecturaAnteriorM3(new BigDecimal("1501.52"))
                .lecturaActualM3(new BigDecimal("1515.70")) // 14.18 m3
                .fotoMedidorUrl("https://r2.gotremi.com/medidor-dic.jpg")
                .build();

        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId())).thenReturn(Optional.of(casaEntity));
        when(lecturaRepository.findByTenantIdAndCasaIdAndPeriodoAnioAndPeriodoMes(tenantId, casaEntity.getId(), 2026, 12))
                .thenReturn(Optional.empty());
        when(tarifaRepository.findByTenantIdAndActivoTrue(tenantId)).thenReturn(Optional.of(tarifaReal));
        when(macroRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 12)).thenReturn(Optional.empty());
        when(lecturaRepository.save(any(LecturaAguaEntity.class))).thenAnswer(i -> i.getArgument(0));

        LecturaAguaResponseDTO response = aguaService.registrarLecturaIndividual(request, tenantId, usuarioId);

        assertEquals(0, new BigDecimal("14.18").compareTo(response.getConsumoM3()));
        assertEquals(0, new BigDecimal("480.13").compareTo(response.getSubtotalConsumo()));
        assertEquals(0, new BigDecimal("32.33").compareTo(response.getCuotaAlcantarillado()));
        assertEquals(0, new BigDecimal("38.10").compareTo(response.getCuotaSaneamiento()));
        assertEquals(0, new BigDecimal("70.43").compareTo(response.getCuotaFija()));
        assertEquals(0, new BigDecimal("550.56").compareTo(response.getMontoTotal()));
        assertEquals(ModoCalculoTarifaAgua.PERDIDA_SUBSIDIO, response.getModoCalculoAplicado());
    }

    @Test
    @DisplayName("Debe mantener tarifa con subsidio en PERDIDA_SUBSIDIO cuando no supera límite (8 m3 -> $286.03)")
    void testRegistrarLectura_PerdidaSubsidio_DentroDelLimite() {
        TarifaAguaConfigEntity tarifaReal = TarifaAguaConfigEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .nombreTarifa("Tarifa Real Boleta 2026")
                .precioM3Base(new BigDecimal("26.95"))
                .precioM3Excedente(new BigDecimal("33.86"))
                .limiteM3Base(new BigDecimal("10.00"))
                .cuotaAlcantarillado(new BigDecimal("32.33"))
                .cuotaSaneamiento(new BigDecimal("38.10"))
                .cuotaFijaMantenimiento(BigDecimal.ZERO)
                .modoCalculo(ModoCalculoTarifaAgua.PERDIDA_SUBSIDIO)
                .activo(true)
                .build();

        LecturaAguaIndividualRequestDTO request = LecturaAguaIndividualRequestDTO.builder()
                .casaId(casaEntity.getId())
                .periodoAnio(2026)
                .periodoMes(12)
                .fechaLectura(LocalDate.now())
                .lecturaAnteriorM3(new BigDecimal("100.00"))
                .lecturaActualM3(new BigDecimal("108.00")) // 8.00 m3
                .fotoMedidorUrl("https://r2.gotremi.com/medidor-dic-8.jpg")
                .build();

        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId())).thenReturn(Optional.of(casaEntity));
        when(lecturaRepository.findByTenantIdAndCasaIdAndPeriodoAnioAndPeriodoMes(tenantId, casaEntity.getId(), 2026, 12))
                .thenReturn(Optional.empty());
        when(tarifaRepository.findByTenantIdAndActivoTrue(tenantId)).thenReturn(Optional.of(tarifaReal));
        when(macroRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 12)).thenReturn(Optional.empty());
        when(lecturaRepository.save(any(LecturaAguaEntity.class))).thenAnswer(i -> i.getArgument(0));

        LecturaAguaResponseDTO response = aguaService.registrarLecturaIndividual(request, tenantId, usuarioId);

        assertEquals(0, new BigDecimal("215.60").compareTo(response.getSubtotalConsumo()));
        assertEquals(0, new BigDecimal("286.03").compareTo(response.getMontoTotal()));
    }

    @Test
    @DisplayName("Debe recalcular lecturas en BORRADOR cuando cambia la tarifa vigente y comparar vs recibo oficial")
    void testRecalcularBorradoresPeriodo() {
        UUID nuevaTarifaId = UUID.randomUUID();
        TarifaAguaConfigEntity tarifaNueva = TarifaAguaConfigEntity.builder()
                .id(nuevaTarifaId)
                .tenantId(tenantId)
                .nombreTarifa("Tarifa Ajustada Dic 2026")
                .precioM3Base(new BigDecimal("26.95"))
                .precioM3Excedente(new BigDecimal("35.00"))
                .limiteM3Base(new BigDecimal("10.00"))
                .cuotaAlcantarillado(new BigDecimal("32.33"))
                .cuotaSaneamiento(new BigDecimal("38.10"))
                .cuotaFijaMantenimiento(BigDecimal.ZERO)
                .modoCalculo(ModoCalculoTarifaAgua.PERDIDA_SUBSIDIO)
                .activo(true)
                .build();

        LecturaAguaEntity borrador = LecturaAguaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .periodoAnio(2026)
                .periodoMes(12)
                .consumoM3(new BigDecimal("12.00"))
                .estatus(EstatusLecturaAgua.BORRADOR)
                .build();

        MacroMedidorLecturaEntity macro = MacroMedidorLecturaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .periodoAnio(2026)
                .periodoMes(12)
                .montoReciboOficial(new BigDecimal("490.00"))
                .build();

        when(tarifaRepository.findByTenantIdAndActivoTrue(tenantId)).thenReturn(Optional.of(tarifaNueva));
        when(lecturaRepository.findByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(
                tenantId, 2026, 12, EstatusLecturaAgua.BORRADOR)).thenReturn(List.of(borrador));
        when(lecturaRepository.save(any(LecturaAguaEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(lecturaRepository.sumMontoTotalPorPeriodo(tenantId, 2026, 12)).thenReturn(new BigDecimal("490.43"));
        when(macroRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 12)).thenReturn(Optional.of(macro));

        RecalculoBorradoresAguaResponseDTO response = aguaService.recalcularBorradoresPeriodo(
                new RecalculoBorradoresAguaRequestDTO(2026, 12), tenantId, usuarioId);

        assertEquals(1, response.totalLecturasRecalculadas());
        assertEquals(nuevaTarifaId, response.tarifaAplicadaId());
        assertEquals(ModoCalculoTarifaAgua.PERDIDA_SUBSIDIO, response.modoCalculoAplicado());
        assertEquals(0, new BigDecimal("490.43").compareTo(borrador.getMontoTotal()));
        assertEquals(0, new BigDecimal("0.43").compareTo(response.diferenciaRecaudacionVsRecibo()));
    }

    @Test
    @DisplayName("Debe calcular precioSugeridoEquilibrioM3 y diferencia en obtenerResumenPeriodo")
    void testObtenerResumenPeriodo_ConEquilibrioFinanciero() {
        MacroMedidorLecturaEntity macro = MacroMedidorLecturaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .periodoAnio(2026)
                .periodoMes(12)
                .consumoTotalM3(new BigDecimal("110.00"))
                .montoReciboOficial(new BigDecimal("4086.00"))
                .build();

        when(casaRepository.countByTenantIdAndEstatus(tenantId, EstatusCasa.ACTIVA)).thenReturn(10L);
        when(lecturaRepository.countByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 12)).thenReturn(10L);
        when(lecturaRepository.countByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(tenantId, 2026, 12, EstatusLecturaAgua.BORRADOR))
                .thenReturn(10L);
        when(lecturaRepository.countByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(tenantId, 2026, 12, EstatusLecturaAgua.APROBADA))
                .thenReturn(0L);
        when(lecturaRepository.sumConsumoM3PorPeriodo(tenantId, 2026, 12)).thenReturn(new BigDecimal("100.00"));
        when(lecturaRepository.sumMontoTotalPorPeriodo(tenantId, 2026, 12)).thenReturn(new BigDecimal("3900.00"));
        when(lecturaRepository.sumCuotaFijaPorPeriodo(tenantId, 2026, 12)).thenReturn(new BigDecimal("700.00"));
        when(macroRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 12)).thenReturn(Optional.of(macro));
        when(lecturaRepository.findByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(tenantId, 2026, 12, EstatusLecturaAgua.APROBADA))
                .thenReturn(List.of());
        when(lecturaRepository.findMaxFechaLecturaPorPeriodo(tenantId, 2026, 12))
                .thenReturn(LocalDate.of(2026, 12, 5));
        when(lecturaRepository.findMinFechaLecturaPorPeriodo(tenantId, 2026, 12))
                .thenReturn(LocalDate.of(2026, 12, 4));

        PeriodoAguaResumenDTO resumen = aguaService.obtenerResumenPeriodo(2026, 12, tenantId);

        // (4086 - 700) / 100 = 33.86 MXN/m3
        assertEquals(0, new BigDecimal("33.86").compareTo(resumen.getPrecioSugeridoEquilibrioM3()));
        // 3900 - 4086 = -186.00 déficit
        assertEquals(0, new BigDecimal("-186.00").compareTo(resumen.getDiferenciaRecaudacionVsRecibo()));
        assertEquals(0, new BigDecimal("4086.00").compareTo(resumen.getMontoReciboOficial()));
        assertEquals(LocalDate.of(2026, 12, 5), resumen.getFechaLectura());
        assertEquals(LocalDate.of(2026, 12, 4), resumen.getFechaPrimeraLectura());
    }

    @Test
    @DisplayName("listarLecturasResidente: Filtra por año/mes para dueño aprobado (solo APROBADA)")
    void testListarLecturasResidente_ConAnioYDueñoAprobado() {
        UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .usuarioId(usuarioId)
                .casa(casaEntity)
                .estatusAprobacion(EstatusAprobacion.APROBADO_ADMIN)
                .build();

        LecturaAguaEntity lectura = LecturaAguaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .periodoAnio(2025)
                .periodoMes(11)
                .consumoM3(new BigDecimal("12.00"))
                .subtotalConsumo(new BigDecimal("323.40"))
                .cuotaFija(new BigDecimal("70.43"))
                .montoTotal(new BigDecimal("393.83"))
                .estatus(EstatusLecturaAgua.APROBADA)
                .build();

        Pageable pageable = PageRequest.of(0, 12);
        when(usuarioCasaRepository.findByTenantIdAndUsuarioId(tenantId, usuarioId, Pageable.unpaged()))
                .thenReturn(new PageImpl<>(List.of(vinculacion)));
        when(lecturaRepository.findAll(ArgumentMatchers.<Specification<LecturaAguaEntity>>any(), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(lectura)));

        Page<LecturaAguaResponseDTO> page = aguaService.listarLecturasResidente(
                casaEntity.getId(), 2025, null, tenantId, usuarioId, false, pageable);

        assertEquals(1, page.getTotalElements());
        assertEquals(2025, page.getContent().get(0).getPeriodoAnio());
        verify(lecturaRepository).findAll(ArgumentMatchers.<Specification<LecturaAguaEntity>>any(), eq(pageable));
    }

    @Test
    @DisplayName("listarLecturasResidente: Bloquea con 403 anti-IDOR si casaId no pertenece al residente")
    void testListarLecturasResidente_CasaAjena_LanzaForbidden() {
        UUID casaAjenaId = UUID.randomUUID();
        UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .usuarioId(usuarioId)
                .casa(casaEntity)
                .estatusAprobacion(EstatusAprobacion.APROBADO_DUENO)
                .build();

        when(usuarioCasaRepository.findByTenantIdAndUsuarioId(tenantId, usuarioId, Pageable.unpaged()))
                .thenReturn(new PageImpl<>(List.of(vinculacion)));

        CondominioException ex = assertThrows(CondominioException.class,
                () -> aguaService.listarLecturasResidente(
                        casaAjenaId, 2026, null, tenantId, usuarioId, false, PageRequest.of(0, 12)));
        assertEquals(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED, ex.getErrorCode());
        verify(lecturaRepository, never()).findAll(ArgumentMatchers.<Specification<LecturaAguaEntity>>any(), any(Pageable.class));
    }

    @Test
    @DisplayName("generarPdfReciboAguaResidente: Bloquea casa ajena (403) y lectura en BORRADOR (404)")
    void testGenerarPdfReciboAguaResidente_AntiBolaYNoBorradores() {
        UUID lecturaId = UUID.randomUUID();
        CasaEntity casaAjena = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .numeroIdentificador("Z-99")
                .build();

        LecturaAguaEntity lecturaAjena = LecturaAguaEntity.builder()
                .id(lecturaId)
                .tenantId(tenantId)
                .casa(casaAjena)
                .estatus(EstatusLecturaAgua.APROBADA)
                .build();

        UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .usuarioId(usuarioId)
                .casa(casaEntity)
                .estatusAprobacion(EstatusAprobacion.APROBADO_ADMIN)
                .build();

        when(lecturaRepository.findByTenantIdAndId(tenantId, lecturaId)).thenReturn(Optional.of(lecturaAjena));
        when(usuarioCasaRepository.findByTenantIdAndUsuarioId(tenantId, usuarioId, Pageable.unpaged()))
                .thenReturn(new PageImpl<>(List.of(vinculacion)));

        CondominioException exAjena = assertThrows(CondominioException.class,
                () -> aguaService.generarPdfReciboAguaResidente(lecturaId, tenantId, usuarioId, false));
        assertEquals(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED, exAjena.getErrorCode());

        LecturaAguaEntity lecturaBorradorPropia = LecturaAguaEntity.builder()
                .id(lecturaId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .estatus(EstatusLecturaAgua.BORRADOR)
                .build();
        when(lecturaRepository.findByTenantIdAndId(tenantId, lecturaId)).thenReturn(Optional.of(lecturaBorradorPropia));

        CondominioException exBorrador = assertThrows(CondominioException.class,
                () -> aguaService.generarPdfReciboAguaResidente(lecturaId, tenantId, usuarioId, false));
        assertEquals(CondominioErrorCode.ERR_AGUA_LECTURA_NOT_FOUND, exBorrador.getErrorCode());
    }

    @Test
    @DisplayName("Hoja de captura: debe sugerir lectura anterior del último período e identificar áreas comunes")
    void obtenerHojaCapturaPeriodo_SugiereAnteriorYMarcaAreaComun() {
        CasaEntity caseta = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .numeroIdentificador("Caseta")
                .tipoUnidad(TipoUnidad.OTRO)
                .estatus(EstatusCasa.ACTIVA)
                .esAreaComun(true)
                .numeroMedidorAgua("170033672")
                .build();

        LecturaAguaEntity previaCasa = LecturaAguaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .periodoAnio(2026)
                .periodoMes(11)
                .lecturaActualM3(BigDecimal.valueOf(807.48))
                .build();

        when(casaRepository.findByTenantIdAndEstatus(tenantId, EstatusCasa.ACTIVA, Pageable.unpaged()))
                .thenReturn(new PageImpl<>(List.of(casaEntity, caseta)));
        when(lecturaRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 12))
                .thenReturn(List.of());
        when(lecturaRepository.findLecturasAnterioresAlPeriodo(tenantId, 2026, 12))
                .thenReturn(List.of(previaCasa));

        List<HojaCapturaAguaItemDTO> hoja = aguaService.obtenerHojaCapturaPeriodo(2026, 12, tenantId);

        assertEquals(2, hoja.size());
        HojaCapturaAguaItemDTO itemCasa = hoja.stream()
                .filter(i -> i.casaId().equals(casaEntity.getId()))
                .findFirst()
                .orElseThrow();
        assertFalse(itemCasa.esAreaComun());
        assertFalse(itemCasa.esPrimeraLectura());
        assertEquals(0, BigDecimal.valueOf(807.48).compareTo(itemCasa.lecturaAnteriorSugeridaM3()));
        assertEquals("2026-11", itemCasa.periodoLecturaAnterior());

        HojaCapturaAguaItemDTO itemCaseta = hoja.stream()
                .filter(i -> i.casaId().equals(caseta.getId()))
                .findFirst()
                .orElseThrow();
        assertTrue(itemCaseta.esAreaComun());
        assertTrue(itemCaseta.esPrimeraLectura());
        assertNull(itemCaseta.lecturaAnteriorSugeridaM3());
    }

    @Test
    @DisplayName("Macro-medidor anterior: debe devolver lecturaActualM3 del período previo")
    void obtenerMacroLecturaAnterior_ExistePrevia_RetornaSugerida() {
        MacroMedidorLecturaEntity previaMacro = MacroMedidorLecturaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .periodoAnio(2026)
                .periodoMes(11)
                .fechaLectura(LocalDate.of(2026, 11, 7))
                .lecturaActualM3(BigDecimal.valueOf(4520.50))
                .build();

        when(macroRepository.findAnterioresAlPeriodo(tenantId, 2026, 12, PageRequest.of(0, 1)))
                .thenReturn(List.of(previaMacro));

        MacroLecturaAnteriorDTO dto = aguaService.obtenerMacroLecturaAnterior(2026, 12, tenantId);

        assertTrue(dto.existeAnterior());
        assertEquals(0, BigDecimal.valueOf(4520.50).compareTo(dto.lecturaAnteriorSugeridaM3()));
        assertEquals("2026-11", dto.periodoAnterior());
        assertEquals(LocalDate.of(2026, 11, 7), dto.fechaLecturaAnterior());
    }

    @Test
    @DisplayName("Registrar lectura individual sin lecturaAnteriorM3 debe autocalcularla del período anterior")
    void registrarLecturaIndividual_SinLecturaAnterior_ResuelveAutomaticamente() {
        LecturaAguaEntity lecturaPrevia = LecturaAguaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .periodoAnio(2026)
                .periodoMes(11)
                .lecturaActualM3(BigDecimal.valueOf(100.00))
                .build();

        LecturaAguaIndividualRequestDTO dto = LecturaAguaIndividualRequestDTO.builder()
                .casaId(casaEntity.getId())
                .periodoAnio(2026)
                .periodoMes(12)
                .fechaLectura(LocalDate.of(2026, 12, 3))
                .lecturaAnteriorM3(null)
                .lecturaActualM3(BigDecimal.valueOf(110.00))
                .fotoMedidorUrl("https://cdn.gotremi.com/foto.jpg")
                .build();

        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId())).thenReturn(Optional.of(casaEntity));
        when(lecturaRepository.findByTenantIdAndCasaIdAndPeriodoAnioAndPeriodoMes(tenantId, casaEntity.getId(), 2026, 12))
                .thenReturn(Optional.empty());
        when(lecturaRepository.findLecturasAnterioresDeCasa(tenantId, casaEntity.getId(), 2026, 12, PageRequest.of(0, 1)))
                .thenReturn(List.of(lecturaPrevia));
        when(tarifaRepository.findByTenantIdAndActivoTrue(tenantId)).thenReturn(Optional.of(tarifaEntity));
        when(macroRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 12))
                .thenReturn(Optional.empty());
        when(lecturaRepository.save(any(LecturaAguaEntity.class))).thenAnswer(i -> {
            LecturaAguaEntity e = i.getArgument(0);
            if (e.getId() == null) {
                e.setId(UUID.randomUUID());
            }
            return e;
        });

        LecturaAguaResponseDTO res = aguaService.registrarLecturaIndividual(dto, tenantId, usuarioId);

        assertEquals(0, BigDecimal.valueOf(100.00).compareTo(res.getLecturaAnteriorM3()));
        assertEquals(0, BigDecimal.valueOf(10.00).compareTo(res.getConsumoM3()));
        assertEquals(EstatusLecturaAgua.BORRADOR, res.getEstatus());
    }

    @Test
    @DisplayName("Aprobar período: unidad esAreaComun aprueba su lectura sin emitir CargoCasa")
    void aprobarPeriodoLecturas_UnidadAreaComun_NoEmiteCargo() {
        CasaEntity caseta = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .numeroIdentificador("Caseta")
                .tipoUnidad(TipoUnidad.OTRO)
                .estatus(EstatusCasa.ACTIVA)
                .esAreaComun(true)
                .build();

        LecturaAguaEntity lecturaCasa = LecturaAguaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .periodoAnio(2026)
                .periodoMes(12)
                .consumoM3(BigDecimal.valueOf(5.00))
                .montoTotal(BigDecimal.valueOf(125.00))
                .estatus(EstatusLecturaAgua.BORRADOR)
                .build();

        LecturaAguaEntity lecturaCaseta = LecturaAguaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(caseta)
                .periodoAnio(2026)
                .periodoMes(12)
                .consumoM3(BigDecimal.valueOf(3.00))
                .montoTotal(BigDecimal.valueOf(95.00))
                .estatus(EstatusLecturaAgua.BORRADOR)
                .build();

        when(lecturaRepository.findByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatusWithCasa(
                tenantId, 2026, 12, EstatusLecturaAgua.BORRADOR))
                .thenReturn(List.of(lecturaCasa, lecturaCaseta));
        when(casaRepository.countByTenantIdAndEstatus(tenantId, EstatusCasa.ACTIVA)).thenReturn(2L);
        when(lecturaRepository.countByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 12)).thenReturn(2L);
        when(lecturaRepository.save(any(LecturaAguaEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(macroRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 12))
                .thenReturn(Optional.empty());

        AprobacionLecturasPeriodoRequestDTO req = new AprobacionLecturasPeriodoRequestDTO(
                2026, 12, 15, LocalDate.of(2026, 12, 5), false);

        AprobacionLecturasPeriodoResponseDTO resp = aguaService.aprobarPeriodoLecturas(req, tenantId, usuarioId);

        assertEquals(2, resp.getTotalLecturasAprobadas());
        assertEquals(1, resp.getTotalCargosGenerados());
        assertEquals(0, BigDecimal.valueOf(125.00).compareTo(resp.getMontoTotalFacturado()));
        assertEquals(0, BigDecimal.valueOf(8.00).compareTo(resp.getTotalM3Facturados()));
        assertEquals(EstatusLecturaAgua.APROBADA, lecturaCaseta.getEstatus());
        verify(cargoCasaService, times(1)).emitirCargoIndividual(any(), eq(tenantId), eq(usuarioId));
    }

    @Test
    @DisplayName("Eliminar lectura APROBADA debe bloquearse con ERR_AGUA_LECTURA_APROBADA_NO_ELIMINABLE (Opción B)")
    void eliminarLecturaIndividual_LecturaAprobada_LanzaExcepcion() {
        UUID lecturaId = UUID.randomUUID();
        LecturaAguaEntity lecturaAprobada = LecturaAguaEntity.builder()
                .id(lecturaId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .estatus(EstatusLecturaAgua.APROBADA)
                .fotoMedidorUrl("https://r2.gotremi.com/aprobada.jpg")
                .build();

        when(lecturaRepository.findByTenantIdAndId(tenantId, lecturaId)).thenReturn(Optional.of(lecturaAprobada));

        CondominioException ex = assertThrows(CondominioException.class,
                () -> aguaService.eliminarLecturaIndividual(lecturaId, tenantId, usuarioId));

        assertEquals(CondominioErrorCode.ERR_AGUA_LECTURA_APROBADA_NO_ELIMINABLE, ex.getErrorCode());
        verify(lecturaRepository, never()).delete(any(LecturaAguaEntity.class));
        verify(fileStorageService, never()).deleteFileByUrl(any(), anyBoolean(), any(), any(), any());
    }

    @Test
    @DisplayName("Editar lectura aprobada sin pago permitiendo lecturaAnteriorM3 null conserva valor previo y recalcula")
    void actualizarLecturaIndividual_SinLecturaAnterior_ConservaAnteriorYRecalcula() {
        UUID lecturaId = UUID.randomUUID();
        LecturaAguaEntity existente = LecturaAguaEntity.builder()
                .id(lecturaId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .tarifa(tarifaEntity)
                .periodoAnio(2026)
                .periodoMes(11)
                .lecturaAnteriorM3(BigDecimal.valueOf(100.00))
                .lecturaActualM3(BigDecimal.valueOf(110.00))
                .consumoM3(BigDecimal.valueOf(10.00))
                .fotoMedidorUrl("https://r2.gotremi.com/foto.jpg")
                .estatus(EstatusLecturaAgua.APROBADA)
                .build();

        CargoCasaEntity cargoPendiente = CargoCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .idReferencia(lecturaId)
                .montoPagado(BigDecimal.ZERO)
                .build();

        LecturaAguaIndividualRequestDTO dto = LecturaAguaIndividualRequestDTO.builder()
                .casaId(casaEntity.getId())
                .periodoAnio(2026)
                .periodoMes(11)
                .fechaLectura(LocalDate.of(2026, 11, 30))
                .lecturaAnteriorM3(null)
                .lecturaActualM3(BigDecimal.valueOf(120.00))
                .fotoMedidorUrl("https://r2.gotremi.com/foto.jpg")
                .build();

        when(lecturaRepository.findByTenantIdAndId(tenantId, lecturaId)).thenReturn(Optional.of(existente));
        when(cargoCasaRepository.findByTenantIdAndTipoCargoAndIdReferencia(tenantId, TipoCargo.AGUA, lecturaId))
                .thenReturn(Optional.of(cargoPendiente));
        when(lecturaRepository.save(any(LecturaAguaEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(macroRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 11))
                .thenReturn(Optional.empty());

        LecturaAguaResponseDTO res = aguaService.actualizarLecturaIndividual(lecturaId, dto, tenantId, usuarioId);

        assertEquals(0, BigDecimal.valueOf(100.00).compareTo(res.getLecturaAnteriorM3()));
        assertEquals(0, BigDecimal.valueOf(20.00).compareTo(res.getConsumoM3()));
        assertTrue(res.getPuedeEditar());
        assertFalse(res.getPuedeEliminar());
        assertFalse(res.getCargoPagado());
        verify(cargoCasaRepository).save(cargoPendiente);
    }

    @Test
    @DisplayName("Listar lecturas período con filtros devuelve banderas puedeEditar/puedeEliminar/cargoPagado/esAreaComun")
    void listarLecturasPeriodo_ConFiltrosYBanderasCargo() {
        UUID idPagada = UUID.randomUUID();
        UUID idPendiente = UUID.randomUUID();

        CasaEntity caseta = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .numeroIdentificador("Caseta")
                .esAreaComun(true)
                .build();

        LecturaAguaEntity lPagada = LecturaAguaEntity.builder()
                .id(idPagada)
                .tenantId(tenantId)
                .casa(casaEntity)
                .periodoAnio(2026)
                .periodoMes(11)
                .estatus(EstatusLecturaAgua.APROBADA)
                .montoTotal(BigDecimal.valueOf(450.00))
                .build();

        LecturaAguaEntity lCasetaBorrador = LecturaAguaEntity.builder()
                .id(idPendiente)
                .tenantId(tenantId)
                .casa(caseta)
                .periodoAnio(2026)
                .periodoMes(11)
                .estatus(EstatusLecturaAgua.BORRADOR)
                .montoTotal(BigDecimal.valueOf(78.74))
                .build();

        CargoCasaEntity cargoPagado = CargoCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .idReferencia(idPagada)
                .montoPagado(BigDecimal.valueOf(450.00))
                .build();

        Pageable pageable = PageRequest.of(0, 10);
        when(lecturaRepository.findAll(ArgumentMatchers.<Specification<LecturaAguaEntity>>any(), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(lPagada, lCasetaBorrador), pageable, 2));
        when(cargoCasaRepository.findByTenantIdAndTipoCargoAndIdReferenciaIn(
                eq(tenantId), eq(TipoCargo.AGUA), any()))
                .thenReturn(List.of(cargoPagado));

        Page<LecturaAguaResponseDTO> page = aguaService.listarLecturasPeriodo(
                2026, 11, "Casa", null, null, null, null, null, null, tenantId, pageable);

        assertEquals(2, page.getContent().size());
        LecturaAguaResponseDTO dtoPagada = page.getContent().get(0);
        assertTrue(dtoPagada.getCargoPagado());
        assertFalse(dtoPagada.getPuedeEditar());
        assertFalse(dtoPagada.getPuedeEliminar());
        assertFalse(dtoPagada.getEsAreaComun());

        LecturaAguaResponseDTO dtoCaseta = page.getContent().get(1);
        assertFalse(dtoCaseta.getCargoPagado());
        assertTrue(dtoCaseta.getPuedeEditar());
        assertTrue(dtoCaseta.getPuedeEliminar());
        assertTrue(dtoCaseta.getEsAreaComun());
    }

    @Test
    @DisplayName("Área común aprobada (Opción 2): debe marcar cargoPagado=true, bloquear edición y no permitir actualizar")
    void areaComunAprobada_MarcaCargoPagadoTrueYBloqueaEdicion() {
        UUID casetaLecturaId = UUID.randomUUID();
        CasaEntity caseta = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .numeroIdentificador("Caseta")
                .esAreaComun(true)
                .build();

        LecturaAguaEntity casetaAprobada = LecturaAguaEntity.builder()
                .id(casetaLecturaId)
                .tenantId(tenantId)
                .casa(caseta)
                .periodoAnio(2026)
                .periodoMes(11)
                .lecturaAnteriorM3(new BigDecimal("182.08"))
                .lecturaActualM3(new BigDecimal("182.32"))
                .consumoM3(new BigDecimal("0.24"))
                .montoTotal(new BigDecimal("78.74"))
                .estatus(EstatusLecturaAgua.APROBADA)
                .build();

        Pageable pageable = PageRequest.of(0, 10);
        when(lecturaRepository.findAll(ArgumentMatchers.<Specification<LecturaAguaEntity>>any(), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(casetaAprobada), pageable, 1));
        when(cargoCasaRepository.findByTenantIdAndTipoCargoAndIdReferenciaIn(
                eq(tenantId), eq(TipoCargo.AGUA), any()))
                .thenReturn(List.of());

        Page<LecturaAguaResponseDTO> page = aguaService.listarLecturasPeriodo(
                2026, 11, null, null, true, null, null, null, null, tenantId, pageable);

        LecturaAguaResponseDTO dto = page.getContent().getFirst();
        assertTrue(dto.getEsAreaComun());
        assertNull(dto.getCargoCasaId());
        assertTrue(dto.getCargoPagado());
        assertFalse(dto.getPuedeEditar());
        assertFalse(dto.getPuedeEliminar());

        when(lecturaRepository.findByTenantIdAndId(tenantId, casetaLecturaId))
                .thenReturn(Optional.of(casetaAprobada));

        LecturaAguaIndividualRequestDTO editReq = LecturaAguaIndividualRequestDTO.builder()
                .casaId(caseta.getId())
                .periodoAnio(2026)
                .periodoMes(11)
                .fechaLectura(LocalDate.of(2026, 11, 30))
                .lecturaActualM3(new BigDecimal("183.00"))
                .fotoMedidorUrl("https://r2.gotremi.com/caseta.png")
                .build();

        CondominioException ex = assertThrows(CondominioException.class,
                () -> aguaService.actualizarLecturaIndividual(casetaLecturaId, editReq, tenantId, usuarioId));

        assertEquals(CondominioErrorCode.ERR_AGUA_CARGO_YA_PAGADO, ex.getErrorCode());
    }

    @Test
    @DisplayName("Hoja de captura: debe incluir fechaLectura cuando la unidad ya fue capturada en el período")
    void obtenerHojaCapturaPeriodo_ConCapturaExistente_RetornaFechaLectura() {
        LecturaAguaEntity capturaDic = LecturaAguaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .periodoAnio(2026)
                .periodoMes(12)
                .fechaLectura(LocalDate.of(2026, 12, 5))
                .lecturaAnteriorM3(new BigDecimal("1073.67"))
                .lecturaActualM3(new BigDecimal("1076.00"))
                .consumoM3(new BigDecimal("2.33"))
                .montoTotal(new BigDecimal("151.14"))
                .estatus(EstatusLecturaAgua.BORRADOR)
                .build();

        when(casaRepository.findByTenantIdAndEstatus(tenantId, EstatusCasa.ACTIVA, Pageable.unpaged()))
                .thenReturn(new PageImpl<>(List.of(casaEntity)));
        when(lecturaRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 12))
                .thenReturn(List.of(capturaDic));
        when(lecturaRepository.findLecturasAnterioresAlPeriodo(tenantId, 2026, 12))
                .thenReturn(List.of());

        List<HojaCapturaAguaItemDTO> hoja = aguaService.obtenerHojaCapturaPeriodo(2026, 12, tenantId);

        assertEquals(1, hoja.size());
        HojaCapturaAguaItemDTO item = hoja.getFirst();
        assertTrue(item.yaCapturadaEnPeriodo());
        assertEquals(LocalDate.of(2026, 12, 5), item.fechaLectura());
    }

    @Test
    @DisplayName("Aprobar período con soloRegistroHistorico=true: aprueba sin generar CargoCasa y marca esHistorico=true")
    void aprobarPeriodoLecturas_SoloRegistroHistorico_NoEmiteCargosYMarcaEsHistorico() {
        LecturaAguaEntity lecturaAgosto = LecturaAguaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .periodoAnio(2026)
                .periodoMes(8)
                .consumoM3(new BigDecimal("12.00"))
                .montoTotal(new BigDecimal("476.75"))
                .estatus(EstatusLecturaAgua.BORRADOR)
                .build();

        when(lecturaRepository.findByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatusWithCasa(
                tenantId, 2026, 8, EstatusLecturaAgua.BORRADOR))
                .thenReturn(List.of(lecturaAgosto));
        when(casaRepository.countByTenantIdAndEstatus(tenantId, EstatusCasa.ACTIVA)).thenReturn(1L);
        when(lecturaRepository.countByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 8)).thenReturn(1L);
        when(lecturaRepository.save(any(LecturaAguaEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(macroRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 8))
                .thenReturn(Optional.empty());

        AprobacionLecturasPeriodoRequestDTO req = new AprobacionLecturasPeriodoRequestDTO(
                2026, 8, 15, LocalDate.of(2026, 8, 31), false, true);

        AprobacionLecturasPeriodoResponseDTO resp = aguaService.aprobarPeriodoLecturas(req, tenantId, usuarioId);

        assertEquals(1, resp.getTotalLecturasAprobadas());
        assertEquals(0, resp.getTotalCargosGenerados());
        assertEquals(0, BigDecimal.ZERO.compareTo(resp.getMontoTotalFacturado()));
        assertEquals(0, new BigDecimal("12.00").compareTo(resp.getTotalM3Facturados()));
        assertTrue(Boolean.TRUE.equals(resp.getSoloRegistroHistorico()));
        assertEquals(EstatusLecturaAgua.APROBADA, lecturaAgosto.getEstatus());
        assertTrue(Boolean.TRUE.equals(lecturaAgosto.getEsHistorico()));
        verify(cargoCasaService, never()).emitirCargoIndividual(any(), any(), any());
    }

    @Test
    @DisplayName("Lectura histórica aprobada: marca esHistorico=true, cargoPagado=true y bloquea edición")
    void lecturaHistoricaAprobada_MarcaCargoPagadoTrueYBloqueaEdicion() {
        UUID histId = UUID.randomUUID();
        LecturaAguaEntity lecturaHist = LecturaAguaEntity.builder()
                .id(histId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .periodoAnio(2026)
                .periodoMes(8)
                .lecturaAnteriorM3(new BigDecimal("500.00"))
                .lecturaActualM3(new BigDecimal("510.00"))
                .consumoM3(new BigDecimal("10.00"))
                .montoTotal(new BigDecimal("339.93"))
                .estatus(EstatusLecturaAgua.APROBADA)
                .esHistorico(true)
                .build();

        Pageable pageable = PageRequest.of(0, 10);
        when(lecturaRepository.findAll(ArgumentMatchers.<Specification<LecturaAguaEntity>>any(), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(lecturaHist), pageable, 1));
        when(cargoCasaRepository.findByTenantIdAndTipoCargoAndIdReferenciaIn(
                eq(tenantId), eq(TipoCargo.AGUA), any()))
                .thenReturn(List.of());

        Page<LecturaAguaResponseDTO> page = aguaService.listarLecturasPeriodo(
                2026, 8, null, null, null, null, null, null, null, tenantId, pageable);

        LecturaAguaResponseDTO dto = page.getContent().getFirst();
        assertTrue(dto.getEsHistorico());
        assertNull(dto.getCargoCasaId());
        assertTrue(dto.getCargoPagado());
        assertFalse(dto.getPuedeEditar());
        assertFalse(dto.getPuedeEliminar());

        when(lecturaRepository.findByTenantIdAndId(tenantId, histId))
                .thenReturn(Optional.of(lecturaHist));

        LecturaAguaIndividualRequestDTO editReq = LecturaAguaIndividualRequestDTO.builder()
                .casaId(casaEntity.getId())
                .periodoAnio(2026)
                .periodoMes(8)
                .fechaLectura(LocalDate.of(2026, 8, 31))
                .lecturaActualM3(new BigDecimal("515.00"))
                .fotoMedidorUrl("https://r2.gotremi.com/hist.png")
                .build();

        CondominioException ex = assertThrows(CondominioException.class,
                () -> aguaService.actualizarLecturaIndividual(histId, editReq, tenantId, usuarioId));

        assertEquals(CondominioErrorCode.ERR_AGUA_CARGO_YA_PAGADO, ex.getErrorCode());
    }

    @Test
    @DisplayName("PDF Septiembre 2026: evita 'Casa Casa 2', excluye meses posteriores, marca HISTÓRICO y genera SVG 2 años")
    @SuppressWarnings("unchecked")
    void generarPdfReciboAgua_Septiembre_NoIncluyeMesesPosterioresYGeneraSvgComparativo() {
        UUID lecturaId = UUID.randomUUID();
        CasaEntity casa2 = CasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .numeroIdentificador("Casa 2")
                .tipoUnidad(TipoUnidad.CASA)
                .estatus(EstatusCasa.ACTIVA)
                .build();

        LecturaAguaEntity sep2025 = LecturaAguaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casa2)
                .periodoAnio(2025)
                .periodoMes(9)
                .consumoM3(new BigDecimal("9.00"))
                .build();

        LecturaAguaEntity sep2026 = LecturaAguaEntity.builder()
                .id(lecturaId)
                .tenantId(tenantId)
                .casa(casa2)
                .tarifa(tarifaEntity)
                .periodoAnio(2026)
                .periodoMes(9)
                .fechaLectura(LocalDate.of(2026, 9, 30))
                .lecturaAnteriorM3(new BigDecimal("2405.12"))
                .lecturaActualM3(new BigDecimal("2410.12"))
                .consumoM3(new BigDecimal("5.00"))
                .subtotalConsumo(new BigDecimal("173.20"))
                .cuotaAlcantarillado(new BigDecimal("32.33"))
                .cuotaSaneamiento(new BigDecimal("38.10"))
                .cuotaFija(new BigDecimal("70.43"))
                .montoTotal(new BigDecimal("243.63"))
                .esHistorico(true)
                .estatus(EstatusLecturaAgua.APROBADA)
                .createdAt(OffsetDateTime.now())
                .build();

        // Defensa adicional: incluso si llegara una lectura de Octubre 2026, debe filtrarse en memoria también
        LecturaAguaEntity oct2026 = LecturaAguaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casa2)
                .periodoAnio(2026)
                .periodoMes(10)
                .consumoM3(new BigDecimal("32.00"))
                .build();

        when(lecturaRepository.findByTenantIdAndId(tenantId, lecturaId)).thenReturn(Optional.of(sep2026));
        when(cargoCasaRepository.findByTenantIdAndTipoCargoAndIdReferencia(tenantId, TipoCargo.AGUA, lecturaId))
                .thenReturn(Optional.empty());
        when(lecturaRepository.findHistorialComparativoAnualHastaPeriodo(tenantId, casa2.getId(), 2025, 2026, 9))
                .thenReturn(List.of(sep2025, sep2026, oct2026));
        when(pdfGeneratorService.generatePdfFromTemplate(eq("pdf/recibo_agua_cea"), any()))
                .thenReturn("%PDF-1.4".getBytes());

        aguaService.generarPdfReciboAgua(lecturaId, tenantId);

        ArgumentCaptor<Map<String, Object>> varsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(pdfGeneratorService).generatePdfFromTemplate(eq("pdf/recibo_agua_cea"), varsCaptor.capture());
        Map<String, Object> vars = varsCaptor.getValue();

        assertEquals("Casa 2", vars.get("casaNumero"));
        assertEquals("HISTÓRICO", vars.get("cargoEstatus"));
        assertEquals("HISTORICO", vars.get("cargoEstatusCss"));
        assertEquals(2025, vars.get("anioAnterior"));
        assertEquals(2026, vars.get("anioActual"));
        // Promedio de 9.00 y 5.00 = 7.0 (sin contar los 32.00 de Octubre)
        assertEquals(0, new BigDecimal("7.0").compareTo((BigDecimal) vars.get("consumoPromedio")));

        String svg = (String) vars.get("graficaComparativaSvg");
        assertNotNull(svg);
        assertTrue(svg.startsWith("<svg "));
        assertTrue(svg.contains("xmlns=\"http://www.w3.org/2000/svg\""));
        assertTrue(svg.contains(">Sep</text>"));
        assertFalse(svg.contains(">32<"));
    }

    @Test
    @DisplayName("Residente: mis-lecturas resuelve en lote recibo general CEA y foto macromedidor sin N+1 y proxy seguro anti-BOLA")
    void residente_MisLecturasEnriqueceReciboYFotoMacroConProxySeguro() {
        UUID lecturaId = UUID.randomUUID();
        UUID casaId = casaEntity.getId();
        Pageable pageable = PageRequest.of(0, 12);

        UsuarioCasaEntity vinculacionAprobada = UsuarioCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .usuarioId(usuarioId)
                .estatusAprobacion(EstatusAprobacion.APROBADO_ADMIN)
                .build();
        when(usuarioCasaRepository.findByTenantIdAndUsuarioId(tenantId, usuarioId, Pageable.unpaged()))
                .thenReturn(new PageImpl<>(List.of(vinculacionAprobada)));

        LecturaAguaEntity lecturaAprobada = LecturaAguaEntity.builder()
                .id(lecturaId)
                .tenantId(tenantId)
                .casa(casaEntity)
                .macroLectura(null) // Simulamos captura previa sin macroLectura vinculada directamente
                .periodoAnio(2026)
                .periodoMes(3)
                .fechaLectura(LocalDate.of(2026, 3, 31))
                .lecturaAnteriorM3(new BigDecimal("100.00"))
                .lecturaActualM3(new BigDecimal("110.00"))
                .consumoM3(new BigDecimal("10.00"))
                .subtotalConsumo(new BigDecimal("269.50"))
                .cuotaFija(new BigDecimal("70.43"))
                .montoTotal(new BigDecimal("339.93"))
                .estatus(EstatusLecturaAgua.APROBADA)
                .build();

        MacroMedidorLecturaEntity macroMarzo = MacroMedidorLecturaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .periodoAnio(2026)
                .periodoMes(3)
                .fotoReciboOficialUrl("https://pub.r2.dev/tenants/tenant-condo-1/recibo-cea-marzo.pdf")
                .fotoMacroMedidorUrl("https://pub.r2.dev/tenants/tenant-condo-1/macro-marzo.jpg")
                .build();

        when(lecturaRepository.findAll(ArgumentMatchers.<Specification<LecturaAguaEntity>>any(), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(lecturaAprobada), pageable, 1));
        when(macroRepository.findByTenantIdAndPeriodoAnioIn(eq(tenantId), argThat(anios -> anios.contains(2026))))
                .thenReturn(List.of(macroMarzo));

        Page<LecturaAguaResponseDTO> page = aguaService.listarLecturasResidente(
                casaId, 2026, null, tenantId, usuarioId, false, pageable);

        assertEquals(1, page.getTotalElements());
        LecturaAguaResponseDTO item = page.getContent().get(0);
        assertEquals(macroMarzo.getId(), item.getMacroLecturaId());
        assertEquals("https://pub.r2.dev/tenants/tenant-condo-1/recibo-cea-marzo.pdf", item.getFotoReciboOficialUrl());
        assertEquals("https://pub.r2.dev/tenants/tenant-condo-1/macro-marzo.jpg", item.getFotoMacroMedidorUrl());
        verify(macroRepository, times(1)).findByTenantIdAndPeriodoAnioIn(eq(tenantId), any());

        // Proxy de descarga de recibo general CEA y foto macromedidor
        when(lecturaRepository.findByTenantIdAndId(tenantId, lecturaId)).thenReturn(Optional.of(lecturaAprobada));
        when(macroRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 3))
                .thenReturn(Optional.of(macroMarzo));
        when(fileStorageService.downloadFileByReference(
                eq(macroMarzo.getFotoReciboOficialUrl()), eq(tenantId), eq(usuarioId.toString()), eq("10.0.0.1")))
                .thenReturn(new FileDownloadDTO(new byte[]{1, 2}, "application/pdf", "recibo-cea-marzo.pdf", 2));
        when(fileStorageService.downloadFileByReference(
                eq(macroMarzo.getFotoMacroMedidorUrl()), eq(tenantId), eq(usuarioId.toString()), eq("10.0.0.1")))
                .thenReturn(new FileDownloadDTO(new byte[]{3, 4}, "image/jpeg", "macro-marzo.jpg", 2));

        FileDownloadDTO recibo = aguaService.descargarReciboGeneralResidente(lecturaId, tenantId, usuarioId, false, "10.0.0.1");
        assertEquals("recibo-cea-marzo.pdf", recibo.filename());

        FileDownloadDTO fotoMacro = aguaService.descargarFotoMacroResidente(lecturaId, tenantId, usuarioId, false, "10.0.0.1");
        assertEquals("macro-marzo.jpg", fotoMacro.filename());

        // Bloqueo si la lectura aún está en BORRADOR para residente
        lecturaAprobada.setEstatus(EstatusLecturaAgua.BORRADOR);
        CondominioException exBorrador = assertThrows(CondominioException.class,
                () -> aguaService.descargarReciboGeneralResidente(lecturaId, tenantId, usuarioId, false, "10.0.0.1"));
        assertEquals(CondominioErrorCode.ERR_AGUA_LECTURA_NOT_FOUND, exBorrador.getErrorCode());

        // Bloqueo anti-IDOR si consulta un vecino sin vinculación aprobada
        lecturaAprobada.setEstatus(EstatusLecturaAgua.APROBADA);
        UUID otroUsuario = UUID.randomUUID();
        when(usuarioCasaRepository.findByTenantIdAndUsuarioId(tenantId, otroUsuario, Pageable.unpaged()))
                .thenReturn(Page.empty());
        CondominioException exIdor = assertThrows(CondominioException.class,
                () -> aguaService.descargarReciboGeneralResidente(lecturaId, tenantId, otroUsuario, false, "10.0.0.1"));
        assertEquals(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED, exIdor.getErrorCode());

        // Error 404 si el período no tiene recibo general adjunto
        macroMarzo.setFotoReciboOficialUrl(null);
        CondominioException exSinRecibo = assertThrows(CondominioException.class,
                () -> aguaService.descargarReciboGeneralResidente(lecturaId, tenantId, usuarioId, false, "10.0.0.1"));
        assertEquals(CondominioErrorCode.ERR_AGUA_MACRO_NOT_FOUND, exSinRecibo.getErrorCode());
    }
}
