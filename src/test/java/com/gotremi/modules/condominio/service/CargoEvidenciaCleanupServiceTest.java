package com.gotremi.modules.condominio.service;

import com.gotremi.core.storage.entity.ArchivoEntity;
import com.gotremi.core.storage.repository.ArchivoRepository;
import com.gotremi.core.storage.service.FileStorageService;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.MultaRepository;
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
}
