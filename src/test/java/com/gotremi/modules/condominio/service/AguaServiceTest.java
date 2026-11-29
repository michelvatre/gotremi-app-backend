package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.entity.*;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.enums.TipoUnidad;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.*;
import com.gotremi.modules.condominio.service.impl.AguaServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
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
        when(lecturaRepository.findByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(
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
        when(lecturaRepository.findByTenantIdAndCasaIdOrderByPeriodoAnioDescPeriodoMesDesc(eq(tenantId), eq(casaEntity.getId()), any()))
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
    @DisplayName("Debe purgar fotos antiguas (> 4 meses) al registrar macro-medidor preservando los datos de consumo")
    void testRegistrarMacroMedidor_PurgaFotosAntiguas4Meses() {
        // Registro en Mayo 2026 (mes 5) -> límite 4 meses atrás es Enero 2026 (mes 1)
        MacroLecturaRequestDTO request = MacroLecturaRequestDTO.builder()
                .periodoAnio(2026)
                .periodoMes(5)
                .fechaLectura(LocalDate.now())
                .lecturaAnteriorM3(BigDecimal.valueOf(1000))
                .lecturaActualM3(BigDecimal.valueOf(1500))
                .montoReciboOficial(BigDecimal.valueOf(7500))
                .fotoMacroMedidorUrl("https://r2.gotremi.com/macro-mayo.jpg")
                .build();

        MacroMedidorLecturaEntity macroEnero = MacroMedidorLecturaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .periodoAnio(2026)
                .periodoMes(1)
                .consumoTotalM3(BigDecimal.valueOf(400))
                .fotoMacroMedidorUrl("https://r2.gotremi.com/macro-enero.jpg")
                .build();

        when(macroRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 5)).thenReturn(Optional.empty());
        when(macroRepository.save(any(MacroMedidorLecturaEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(macroRepository.findLecturasAntiguasConFotos(eq(tenantId), eq(2026), eq(1)))
                .thenReturn(List.of(macroEnero));

        MacroLecturaResponseDTO response = aguaService.registrarMacroMedidor(request, tenantId, usuarioId);

        assertNotNull(response);
        // Verificar que se borró el archivo en storage R2
        verify(fileStorageService, times(1)).deleteFileByUrl(eq("https://r2.gotremi.com/macro-enero.jpg"), eq(true), eq(tenantId), any(), any());
        // Verificar que la URL en la entidad quedó null pero el consumo se conservó
        assertNull(macroEnero.getFotoMacroMedidorUrl());
        assertEquals(BigDecimal.valueOf(400), macroEnero.getConsumoTotalM3());
        verify(macroRepository, atLeastOnce()).save(macroEnero);
    }

    @Test
    @DisplayName("Debe purgar fotos individuales antiguas (> 4 meses) al registrar lectura individual preservando los datos")
    void testRegistrarLecturaIndividual_PurgaFotosAntiguas4Meses() {
        LecturaAguaIndividualRequestDTO request = LecturaAguaIndividualRequestDTO.builder()
                .casaId(casaEntity.getId())
                .periodoAnio(2026)
                .periodoMes(5)
                .fechaLectura(LocalDate.now())
                .lecturaAnteriorM3(BigDecimal.valueOf(100))
                .lecturaActualM3(BigDecimal.valueOf(120))
                .fotoMedidorUrl("https://r2.gotremi.com/medidor-mayo.jpg")
                .build();

        LecturaAguaEntity lecturaEnero = LecturaAguaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .casa(casaEntity)
                .periodoAnio(2026)
                .periodoMes(1)
                .consumoM3(BigDecimal.valueOf(18))
                .fotoMedidorUrl("https://r2.gotremi.com/medidor-enero.jpg")
                .build();

        when(casaRepository.findByTenantIdAndId(tenantId, casaEntity.getId())).thenReturn(Optional.of(casaEntity));
        when(lecturaRepository.findByTenantIdAndCasaIdAndPeriodoAnioAndPeriodoMes(tenantId, casaEntity.getId(), 2026, 5))
                .thenReturn(Optional.empty());
        when(tarifaRepository.findByTenantIdAndActivoTrue(tenantId)).thenReturn(Optional.of(tarifaEntity));
        when(macroRepository.findByTenantIdAndPeriodoAnioAndPeriodoMes(tenantId, 2026, 5)).thenReturn(Optional.empty());
        when(lecturaRepository.save(any(LecturaAguaEntity.class))).thenAnswer(i -> i.getArgument(0));

        when(lecturaRepository.findLecturasAntiguasConFotos(eq(tenantId), eq(2026), eq(1)))
                .thenReturn(List.of(lecturaEnero));

        LecturaAguaResponseDTO response = aguaService.registrarLecturaIndividual(request, tenantId, usuarioId);

        assertNotNull(response);
        verify(fileStorageService, times(1)).deleteFileByUrl(eq("https://r2.gotremi.com/medidor-enero.jpg"), eq(true), eq(tenantId), any(), any());
        assertNull(lecturaEnero.getFotoMedidorUrl());
        assertEquals(BigDecimal.valueOf(18), lecturaEnero.getConsumoM3());
        verify(lecturaRepository, atLeastOnce()).save(lecturaEnero);
    }
}
