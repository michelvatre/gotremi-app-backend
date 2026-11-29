package com.gotremi.modules.condominio.service.impl;

import com.gotremi.core.storage.entity.ArchivoEntity;
import com.gotremi.core.storage.repository.ArchivoRepository;
import com.gotremi.core.storage.service.FileStorageService;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.MultaRepository;
import com.gotremi.modules.condominio.service.CargoEvidenciaCleanupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class CargoEvidenciaCleanupServiceImpl implements CargoEvidenciaCleanupService {

    private final CargoCasaRepository cargoCasaRepository;
    private final ArchivoRepository archivoRepository;
    private final MultaRepository multaRepository;
    private final FileStorageService fileStorageService;

    private static final Set<String> MODULOS_EVIDENCIAS = Set.of(
            "EVIDENCIAS_CARGO",
            "EVIDENCIA_CARGO",
            "CARGOS",
            "EVIDENCIAS_MULTAS",
            "EVIDENCIA_MULTA",
            "MULTAS"
    );

    @Override
    @Transactional
    public int purgarEvidenciasCargosPagadosAntiguos(int diasAntiguedad) {
        int dias = Math.max(1, diasAntiguedad);
        OffsetDateTime fechaLimite = OffsetDateTime.now().minusDays(dias);

        log.debug("Paso 1/2 - Buscando evidencias de cargos liquidados con fecha de pago anterior a {}", fechaLimite);
        List<CargoCasaEntity> candidatos = cargoCasaRepository.findCargosPagadosConEvidenciaAntiguos(fechaLimite);

        if (candidatos.isEmpty()) {
            log.debug("No se encontraron cargos pagados con evidencias pendientes de purga.");
            return 0;
        }

        log.info("Paso 2/2 - Purgando evidencias de {} cargos liquidados (>{} días de pago).", candidatos.size(), dias);
        int totalPurgados = 0;

        for (CargoCasaEntity cargo : candidatos) {
            String url = cargo.getEvidenciaUrl();
            if (url == null || url.isBlank()) {
                continue;
            }

            try {
                fileStorageService.deleteFileByUrl(url, true, cargo.getTenantId(), "SYSTEM_CLEANUP", "127.0.0.1");
                cargo.setEvidenciaUrl(null);
                cargoCasaRepository.save(cargo);
                totalPurgados++;
                log.debug("Evidencia purgada con éxito para cargoId={}, url={}", cargo.getId(), url);
            } catch (Exception e) {
                log.warn("Fallo al purgar archivo de evidencia para cargo {}: {}", cargo.getId(), e.getMessage());
            }
        }

        log.info("Culminada purga de evidencias en cargos liquidados. Total archivos eliminados={}", totalPurgados);
        return totalPurgados;
    }

    @Override
    @Transactional
    public int purgarArchivosFantasmaSinReferencia(int horasAntiguedad) {
        int horas = Math.max(1, horasAntiguedad);
        OffsetDateTime fechaLimite = OffsetDateTime.now().minusHours(horas);

        log.debug("Paso 1/2 - Buscando archivos de evidencia en almacenamiento anteriores a {} sin vincular.", fechaLimite);
        List<ArchivoEntity> archivosCandidatos = archivoRepository.findCandidatosLimpieza(MODULOS_EVIDENCIAS, fechaLimite);

        if (archivosCandidatos.isEmpty()) {
            log.debug("No se encontraron archivos de módulos de evidencia candidatos a limpieza.");
            return 0;
        }

        log.info("Paso 2/2 - Evaluando {} archivos de storage para detección de huérfanos/fantasmas.", archivosCandidatos.size());
        int totalFantasmasPurgados = 0;

        for (ArchivoEntity archivo : archivosCandidatos) {
            String urlPublica = archivo.getUrlPublica();
            if (urlPublica == null || urlPublica.isBlank()) {
                continue;
            }

            boolean referenciadoEnCargos = cargoCasaRepository.existsByEvidenciaUrl(urlPublica);
            boolean referenciadoEnMultas = multaRepository.existsByEvidenciaImagenUrl(urlPublica)
                    || multaRepository.existsByEvidenciaDocumentoUrl(urlPublica);

            if (!referenciadoEnCargos && !referenciadoEnMultas) {
                try {
                    fileStorageService.deleteFile(archivo.getId(), true, archivo.getTenantId(), "SYSTEM_CLEANUP", "127.0.0.1");
                    totalFantasmasPurgados++;
                    log.info("Archivo fantasma purgado del bucket R2 y BD: id={}, storageKey={}, creadoHace={}h",
                            archivo.getId(), archivo.getStorageKey(), java.time.Duration.between(archivo.getCreatedAt(), OffsetDateTime.now()).toHours());
                } catch (Exception e) {
                    log.warn("No se pudo purgar archivo fantasma {}: {}", archivo.getId(), e.getMessage());
                }
            }
        }

        log.info("Culminada purga de archivos fantasma. Total eliminados={}", totalFantasmasPurgados);
        return totalFantasmasPurgados;
    }
}
