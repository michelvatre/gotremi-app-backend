package com.gotremi.modules.condominio.service;

import com.gotremi.core.storage.entity.ArchivoEntity;
import com.gotremi.core.storage.repository.ArchivoRepository;
import com.gotremi.core.storage.service.FileStorageService;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.LecturaAguaEntity;
import com.gotremi.modules.condominio.entity.MacroMedidorLecturaEntity;
import com.gotremi.modules.condominio.entity.MovimientoCajaCondominioEntity;
import com.gotremi.modules.condominio.entity.MultaEntity;
import com.gotremi.modules.condominio.entity.PagoEntity;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.EstatusMulta;
import com.gotremi.modules.condominio.enums.EstatusPago;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.LecturaAguaRepository;
import com.gotremi.modules.condominio.repository.MacroMedidorLecturaRepository;
import com.gotremi.modules.condominio.repository.MovimientoCajaCondominioRepository;
import com.gotremi.modules.condominio.repository.MultaRepository;
import com.gotremi.modules.condominio.repository.PagoRepository;
import com.gotremi.modules.condominio.service.impl.CargoEvidenciaCleanupServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CargoEvidenciaCleanupServiceTest {

    @Mock
    private CargoCasaRepository cargoCasaRepository;

    @Mock
    private ArchivoRepository archivoRepository;

    @Mock
    private MultaRepository multaRepository;

    @Mock
    private LecturaAguaRepository lecturaAguaRepository;

    @Mock
    private MacroMedidorLecturaRepository macroMedidorLecturaRepository;

    @Mock
    private PagoRepository pagoRepository;

    @Mock
    private MovimientoCajaCondominioRepository movimientoCajaCondominioRepository;

    @Mock
    private FileStorageService fileStorageService;

    @InjectMocks
    private CargoEvidenciaCleanupServiceImpl cleanupService;

    private static final String TENANT_ID = "tenant-test-1";

    @Test
    @DisplayName("purgarEvidenciasCargosPagadosAntiguos: Elimina archivos en R2 y actualiza entidad")
    void purgarEvidenciasCargosPagadosAntiguos_EliminaEvidenciasYActualizaCargos() {
        String evidencia = "https://pub-r2.dev/evidencia_antigua.jpg";
        CargoCasaEntity cargo = CargoCasaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .estatus(EstatusCargo.PAGADO)
                .evidenciaUrl(evidencia)
                .fechaPagoCompleto(OffsetDateTime.now().minusDays(35))
                .build();

        when(cargoCasaRepository.findCargosPagadosConEvidenciaAntiguos(any(OffsetDateTime.class)))
                .thenReturn(List.of(cargo));

        int purgados = cleanupService.purgarEvidenciasCargosPagadosAntiguos(30);

        assertThat(purgados).isEqualTo(1);
        assertThat(cargo.getEvidenciaUrl()).isNull();
        verify(fileStorageService).deleteFileByUrl(eq(evidencia), eq(true), eq(TENANT_ID), eq("SYSTEM_CLEANUP"), eq("127.0.0.1"));
        verify(cargoCasaRepository).save(cargo);
    }

    @Test
    @DisplayName("purgarArchivosFantasmaSinReferencia: Purga archivos en R2 no vinculados a cargos ni multas")
    void purgarArchivosFantasmaSinReferencia_EliminaArchivosHuerfanos() {
        UUID archivoId = UUID.randomUUID();
        String urlPublica = "https://pub-r2.dev/fantasma.jpg";
        ArchivoEntity archivo = ArchivoEntity.builder()
                .id(archivoId)
                .tenantId(TENANT_ID)
                .modulo("EVIDENCIAS_CARGO")
                .urlPublica(urlPublica)
                .storageKey("tenants/test/EVIDENCIAS_CARGO/fantasma.jpg")
                .createdAt(OffsetDateTime.now().minusHours(30))
                .build();

        when(archivoRepository.findCandidatosLimpieza(any(), any(OffsetDateTime.class)))
                .thenReturn(List.of(archivo));
        when(cargoCasaRepository.existsByEvidenciaUrl(urlPublica)).thenReturn(false);
        when(multaRepository.existsByEvidenciaImagenUrl(urlPublica)).thenReturn(false);
        when(multaRepository.existsByEvidenciaDocumentoUrl(urlPublica)).thenReturn(false);
        when(lecturaAguaRepository.existsByFotoMedidorUrl(urlPublica)).thenReturn(false);
        when(macroMedidorLecturaRepository.existsByFotoMacroMedidorUrlOrFotoReciboOficialUrl(urlPublica, urlPublica)).thenReturn(false);

        int purgados = cleanupService.purgarArchivosFantasmaSinReferencia(24);

        assertThat(purgados).isEqualTo(1);
        verify(fileStorageService).deleteFile(eq(archivoId), eq(true), eq(TENANT_ID), eq("SYSTEM_CLEANUP"), eq("127.0.0.1"));
    }

    @Test
    @DisplayName("purgarArchivosFantasmaSinReferencia: Omite archivo si ya está referenciado en un cargo")
    void purgarArchivosFantasmaSinReferencia_NoEliminaArchivosReferenciados() {
        UUID archivoId = UUID.randomUUID();
        String urlPublica = "https://pub-r2.dev/valido.jpg";
        ArchivoEntity archivo = ArchivoEntity.builder()
                .id(archivoId)
                .tenantId(TENANT_ID)
                .modulo("EVIDENCIAS_CARGO")
                .urlPublica(urlPublica)
                .storageKey("tenants/test/EVIDENCIAS_CARGO/valido.jpg")
                .createdAt(OffsetDateTime.now().minusHours(30))
                .build();

        when(archivoRepository.findCandidatosLimpieza(any(), any(OffsetDateTime.class)))
                .thenReturn(List.of(archivo));
        when(cargoCasaRepository.existsByEvidenciaUrl(urlPublica)).thenReturn(true);

        int purgados = cleanupService.purgarArchivosFantasmaSinReferencia(24);

        assertThat(purgados).isEqualTo(0);
        verify(fileStorageService, never()).deleteFile(any(), any(Boolean.class), any(), any(), any());
    }

    @Test
    @DisplayName("purgarArchivosFantasmaSinReferencia: Omite foto si está referenciada en una lectura de agua")
    void purgarArchivosFantasmaSinReferencia_NoEliminaFotoDeLecturaAgua() {
        UUID archivoId = UUID.randomUUID();
        String urlPublica = "https://pub-r2.dev/medidor_valido.jpg";
        ArchivoEntity archivo = ArchivoEntity.builder()
                .id(archivoId)
                .tenantId(TENANT_ID)
                .modulo("EVIDENCIAS_CARGO")
                .urlPublica(urlPublica)
                .storageKey("tenants/test/EVIDENCIAS_CARGO/medidor_valido.jpg")
                .createdAt(OffsetDateTime.now().minusHours(30))
                .build();

        when(archivoRepository.findCandidatosLimpieza(any(), any(OffsetDateTime.class)))
                .thenReturn(List.of(archivo));
        when(cargoCasaRepository.existsByEvidenciaUrl(urlPublica)).thenReturn(false);
        when(multaRepository.existsByEvidenciaImagenUrl(urlPublica)).thenReturn(false);
        when(multaRepository.existsByEvidenciaDocumentoUrl(urlPublica)).thenReturn(false);
        when(lecturaAguaRepository.existsByFotoMedidorUrl(urlPublica)).thenReturn(true);

        int purgados = cleanupService.purgarArchivosFantasmaSinReferencia(24);

        assertThat(purgados).isEqualTo(0);
        verify(fileStorageService, never()).deleteFile(any(), any(Boolean.class), any(), any(), any());
    }

    @Test
    @DisplayName("purgarEvidenciasAguaAntiguas: Purga pagadas/área común (60d), no pagadas (180d) y macro-medidor (180d)")
    void purgarEvidenciasAguaAntiguas_PurgaPagadasAreaComunNoPagadasYMacro() {
        LecturaAguaEntity lecturaPagada = LecturaAguaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .fotoMedidorUrl("https://pub-r2.dev/agua-pagada.jpg")
                .build();
        LecturaAguaEntity lecturaAreaComun = LecturaAguaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .fotoMedidorUrl("https://pub-r2.dev/agua-caseta.jpg")
                .build();
        LecturaAguaEntity lecturaNoPagada = LecturaAguaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .fotoMedidorUrl("https://pub-r2.dev/agua-morosa.jpg")
                .build();
        MacroMedidorLecturaEntity macro = MacroMedidorLecturaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .fotoMacroMedidorUrl("https://pub-r2.dev/macro-foto.jpg")
                .fotoReciboOficialUrl("https://pub-r2.dev/macro-recibo.pdf")
                .build();

        when(lecturaAguaRepository.findLecturasPagadasConFotoAntiguas(any(OffsetDateTime.class)))
                .thenReturn(List.of(lecturaPagada));
        when(lecturaAguaRepository.findLecturasAreaComunAprobadasConFotoAntiguas(any(OffsetDateTime.class)))
                .thenReturn(List.of(lecturaAreaComun));
        when(lecturaAguaRepository.findLecturasNoPagadasConFotoAntiguas(any(OffsetDateTime.class)))
                .thenReturn(List.of(lecturaNoPagada));
        when(macroMedidorLecturaRepository.findMacroLecturasConFotoAntiguas(any(OffsetDateTime.class)))
                .thenReturn(List.of(macro));

        int purgados = cleanupService.purgarEvidenciasAguaAntiguas(60, 180, 180);

        assertThat(purgados).isEqualTo(5);
        assertThat(lecturaPagada.getFotoMedidorUrl()).isNull();
        assertThat(lecturaAreaComun.getFotoMedidorUrl()).isNull();
        assertThat(lecturaNoPagada.getFotoMedidorUrl()).isNull();
        assertThat(macro.getFotoMacroMedidorUrl()).isNull();
        assertThat(macro.getFotoReciboOficialUrl()).isNull();

        verify(fileStorageService).deleteFileByUrl(eq("https://pub-r2.dev/agua-pagada.jpg"), eq(true), eq(TENANT_ID), eq("SYSTEM_CLEANUP"), eq("127.0.0.1"));
        verify(fileStorageService).deleteFileByUrl(eq("https://pub-r2.dev/agua-caseta.jpg"), eq(true), eq(TENANT_ID), eq("SYSTEM_CLEANUP"), eq("127.0.0.1"));
        verify(fileStorageService).deleteFileByUrl(eq("https://pub-r2.dev/agua-morosa.jpg"), eq(true), eq(TENANT_ID), eq("SYSTEM_CLEANUP"), eq("127.0.0.1"));
        verify(fileStorageService).deleteFileByUrl(eq("https://pub-r2.dev/macro-foto.jpg"), eq(true), eq(TENANT_ID), eq("SYSTEM_CLEANUP"), eq("127.0.0.1"));
        verify(fileStorageService).deleteFileByUrl(eq("https://pub-r2.dev/macro-recibo.pdf"), eq(true), eq(TENANT_ID), eq("SYSTEM_CLEANUP"), eq("127.0.0.1"));
        verify(lecturaAguaRepository).save(lecturaPagada);
        verify(lecturaAguaRepository).save(lecturaAreaComun);
        verify(lecturaAguaRepository).save(lecturaNoPagada);
        verify(macroMedidorLecturaRepository).save(macro);
    }

    @Test
    @DisplayName("purgarEvidenciasPagosOfflineAntiguos: Elimina comprobantes antiguos en R2 y nullifica comprobanteUrl")
    void purgarEvidenciasPagosOfflineAntiguos_EliminaComprobantesAntiguosYNullificaUrl() {
        String voucherUrl = "https://pub-r2.dev/voucher-spei-185d.jpg";
        PagoEntity pagoAntiguo = PagoEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .estatusPago(EstatusPago.APROBADO)
                .comprobanteUrl(voucherUrl)
                .fechaConciliacion(OffsetDateTime.now().minusDays(185))
                .build();

        when(pagoRepository.findPagosConciliadosConComprobanteAntiguos(any(), any(OffsetDateTime.class)))
                .thenReturn(List.of(pagoAntiguo));

        int purgados = cleanupService.purgarEvidenciasPagosOfflineAntiguos(180);

        assertThat(purgados).isEqualTo(1);
        assertThat(pagoAntiguo.getComprobanteUrl()).isNull();
        verify(fileStorageService).deleteFileByUrl(eq(voucherUrl), eq(true), eq(TENANT_ID), eq("SYSTEM_CLEANUP"), eq("127.0.0.1"));
        verify(pagoRepository).save(pagoAntiguo);
    }

    @Test
    @DisplayName("purgarEvidenciasMultasResueltasAntiguas: Purga imagen y documento de multas resueltas (>30d) y nullifica URLs")
    void purgarEvidenciasMultasResueltasAntiguas_EliminaImagenYDocumentoYNullificaUrls() {
        MultaEntity multa = MultaEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .estatus(EstatusMulta.PAGADA)
                .evidenciaImagenUrl("https://pub-r2.dev/multa-foto.jpg")
                .evidenciaDocumentoUrl("https://pub-r2.dev/multa-doc.pdf")
                .build();

        when(multaRepository.findMultasResueltasConEvidenciaAntiguas(any(), any(OffsetDateTime.class)))
                .thenReturn(List.of(multa));

        int purgados = cleanupService.purgarEvidenciasMultasResueltasAntiguas(30);

        assertThat(purgados).isEqualTo(2);
        assertThat(multa.getEvidenciaImagenUrl()).isNull();
        assertThat(multa.getEvidenciaDocumentoUrl()).isNull();
        verify(fileStorageService).deleteFileByUrl(eq("https://pub-r2.dev/multa-foto.jpg"), eq(true), eq(TENANT_ID), eq("SYSTEM_CLEANUP"), eq("127.0.0.1"));
        verify(fileStorageService).deleteFileByUrl(eq("https://pub-r2.dev/multa-doc.pdf"), eq(true), eq(TENANT_ID), eq("SYSTEM_CLEANUP"), eq("127.0.0.1"));
        verify(multaRepository).save(multa);
    }

    @Test
    @DisplayName("purgarFacturasCajaAntiguas: Purga PDF y XML de movimientos de caja antiguos (>540d) y nullifica URLs")
    void purgarFacturasCajaAntiguas_EliminaPdfYXmlYNullificaUrls() {
        MovimientoCajaCondominioEntity mov = MovimientoCajaCondominioEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(TENANT_ID)
                .facturaPdfUrl("https://pub-r2.dev/caja-factura.pdf")
                .facturaXmlUrl("https://pub-r2.dev/caja-factura.xml")
                .build();

        when(movimientoCajaCondominioRepository.findMovimientosConFacturasAntiguas(any(OffsetDateTime.class)))
                .thenReturn(List.of(mov));

        int purgados = cleanupService.purgarFacturasCajaAntiguas(540);

        assertThat(purgados).isEqualTo(2);
        assertThat(mov.getFacturaPdfUrl()).isNull();
        assertThat(mov.getFacturaXmlUrl()).isNull();
        verify(fileStorageService).deleteFileByUrl(eq("https://pub-r2.dev/caja-factura.pdf"), eq(true), eq(TENANT_ID), eq("SYSTEM_CLEANUP"), eq("127.0.0.1"));
        verify(fileStorageService).deleteFileByUrl(eq("https://pub-r2.dev/caja-factura.xml"), eq(true), eq(TENANT_ID), eq("SYSTEM_CLEANUP"), eq("127.0.0.1"));
        verify(movimientoCajaCondominioRepository).save(mov);
    }
}
