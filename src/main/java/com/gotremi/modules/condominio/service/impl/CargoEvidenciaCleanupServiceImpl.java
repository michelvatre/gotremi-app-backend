package com.gotremi.modules.condominio.service.impl;

import com.gotremi.core.storage.entity.ArchivoEntity;
import com.gotremi.core.storage.repository.ArchivoRepository;
import com.gotremi.core.storage.service.FileStorageService;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.LecturaAguaEntity;
import com.gotremi.modules.condominio.entity.MacroMedidorLecturaEntity;
import com.gotremi.modules.condominio.entity.MovimientoCajaCondominioEntity;
import com.gotremi.modules.condominio.entity.MultaEntity;
import com.gotremi.modules.condominio.entity.PagoEntity;
import com.gotremi.modules.condominio.enums.EstatusMulta;
import com.gotremi.modules.condominio.enums.EstatusPago;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.LecturaAguaRepository;
import com.gotremi.modules.condominio.repository.MacroMedidorLecturaRepository;
import com.gotremi.modules.condominio.repository.MovimientoCajaCondominioRepository;
import com.gotremi.modules.condominio.repository.MultaRepository;
import com.gotremi.modules.condominio.repository.PagoRepository;
import com.gotremi.modules.condominio.service.CargoEvidenciaCleanupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CargoEvidenciaCleanupServiceImpl implements CargoEvidenciaCleanupService {

    private final CargoCasaRepository cargoCasaRepository;
    private final ArchivoRepository archivoRepository;
    private final MultaRepository multaRepository;
    private final LecturaAguaRepository lecturaAguaRepository;
    private final MacroMedidorLecturaRepository macroMedidorLecturaRepository;
    private final PagoRepository pagoRepository;
    private final MovimientoCajaCondominioRepository movimientoCajaCondominioRepository;
    private final FileStorageService fileStorageService;

    private static final Set<String> MODULOS_EVIDENCIAS = Set.of(
            "EVIDENCIAS_CARGO",
            "EVIDENCIA_CARGO",
            "CARGOS",
            "EVIDENCIAS_MULTAS",
            "EVIDENCIA_MULTA",
            "MULTAS",
            "EVIDENCIAS_AGUA",
            "EVIDENCIA_AGUA",
            "AGUA",
            "PAGOS_OFFLINE",
            "COMPROBANTES_PAGO",
            "PAGOS"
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
            boolean referenciadoEnAgua = lecturaAguaRepository.existsByFotoMedidorUrl(urlPublica)
                    || macroMedidorLecturaRepository.existsByFotoMacroMedidorUrlOrFotoReciboOficialUrl(urlPublica, urlPublica);
            boolean referenciadoEnPagos = pagoRepository.existsByComprobanteUrl(urlPublica);
            boolean referenciadoEnCaja = movimientoCajaCondominioRepository.existsByFacturaPdfUrlOrFacturaXmlUrl(urlPublica, urlPublica);

            if (!referenciadoEnCargos && !referenciadoEnMultas && !referenciadoEnAgua
                    && !referenciadoEnPagos && !referenciadoEnCaja) {
                try {
                    fileStorageService.deleteFile(archivo.getId(), true, archivo.getTenantId(), "SYSTEM_CLEANUP", "127.0.0.1", true);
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

    @Override
    @Transactional
    public int purgarEvidenciasAguaAntiguas(int diasRetencionPagados, int diasRetencionNoPagados, int diasRetencionMacro) {
        int diasPagados = Math.max(1, diasRetencionPagados);
        int diasNoPagados = Math.max(1, diasRetencionNoPagados);
        int diasMacro = Math.max(1, diasRetencionMacro);

        OffsetDateTime now = OffsetDateTime.now();
        OffsetDateTime limitePagados = now.minusDays(diasPagados);
        OffsetDateTime limiteNoPagados = now.minusDays(diasNoPagados);
        OffsetDateTime limiteMacro = now.minusDays(diasMacro);

        Map<UUID, LecturaAguaEntity> candidatosLecturas = new LinkedHashMap<>();
        lecturaAguaRepository.findLecturasPagadasConFotoAntiguas(limitePagados)
                .forEach(l -> candidatosLecturas.putIfAbsent(l.getId(), l));
        lecturaAguaRepository.findLecturasAreaComunAprobadasConFotoAntiguas(limitePagados)
                .forEach(l -> candidatosLecturas.putIfAbsent(l.getId(), l));
        lecturaAguaRepository.findLecturasNoPagadasConFotoAntiguas(limiteNoPagados)
                .forEach(l -> candidatosLecturas.putIfAbsent(l.getId(), l));

        int totalPurgados = 0;

        for (LecturaAguaEntity lectura : candidatosLecturas.values()) {
            if (eliminarArchivoAguaSeguro(lectura.getFotoMedidorUrl(), lectura.getTenantId(), "lecturaId=" + lectura.getId())) {
                lectura.setFotoMedidorUrl(null);
                lecturaAguaRepository.save(lectura);
                totalPurgados++;
            }
        }

        List<MacroMedidorLecturaEntity> candidatosMacro = macroMedidorLecturaRepository.findMacroLecturasConFotoAntiguas(limiteMacro);
        for (MacroMedidorLecturaEntity macro : candidatosMacro) {
            boolean actualizado = false;
            if (eliminarArchivoAguaSeguro(macro.getFotoMacroMedidorUrl(), macro.getTenantId(), "macroId=" + macro.getId() + " (foto)")) {
                macro.setFotoMacroMedidorUrl(null);
                totalPurgados++;
                actualizado = true;
            }
            if (eliminarArchivoAguaSeguro(macro.getFotoReciboOficialUrl(), macro.getTenantId(), "macroId=" + macro.getId() + " (recibo)")) {
                macro.setFotoReciboOficialUrl(null);
                totalPurgados++;
                actualizado = true;
            }
            if (actualizado) {
                macroMedidorLecturaRepository.save(macro);
            }
        }

        log.info("Culminada purga programada de evidencias de agua. Lecturas evaluadas={}, Macros evaluados={}, Archivos R2 eliminados={}",
                candidatosLecturas.size(), candidatosMacro.size(), totalPurgados);
        return totalPurgados;
    }

    @Override
    @Transactional
    public int purgarEvidenciasPagosOfflineAntiguos(int diasRetencionConciliados) {
        int dias = Math.max(1, diasRetencionConciliados);
        OffsetDateTime fechaLimite = OffsetDateTime.now().minusDays(dias);

        log.debug("Paso 1/2 - Buscando comprobantes de pagos offline conciliados anteriores a {}", fechaLimite);
        List<PagoEntity> candidatos = pagoRepository.findPagosConciliadosConComprobanteAntiguos(
                List.of(EstatusPago.APROBADO, EstatusPago.RECHAZADO), fechaLimite);

        if (candidatos.isEmpty()) {
            log.debug("No se encontraron comprobantes de pagos offline pendientes de purga.");
            return 0;
        }

        log.info("Paso 2/2 - Purgando comprobantes de {} pagos offline conciliados (>{} días).", candidatos.size(), dias);
        int totalPurgados = 0;

        for (PagoEntity pago : candidatos) {
            if (eliminarArchivoAguaSeguro(pago.getComprobanteUrl(), pago.getTenantId(), "pagoId=" + pago.getId())) {
                pago.setComprobanteUrl(null);
                pagoRepository.save(pago);
                totalPurgados++;
            }
        }

        log.info("Culminada purga de comprobantes de pagos offline. Total archivos eliminados={}", totalPurgados);
        return totalPurgados;
    }

    @Override
    @Transactional
    public int purgarEvidenciasMultasResueltasAntiguas(int diasRetencionResueltas) {
        int dias = Math.max(1, diasRetencionResueltas);
        OffsetDateTime fechaLimite = OffsetDateTime.now().minusDays(dias);

        log.debug("Paso 1/2 - Buscando evidencias de multas resueltas anteriores a {}", fechaLimite);
        List<MultaEntity> candidatos = multaRepository.findMultasResueltasConEvidenciaAntiguas(
                List.of(EstatusMulta.PAGADA, EstatusMulta.CANCELADA, EstatusMulta.CONDONADA), fechaLimite);

        if (candidatos.isEmpty()) {
            log.debug("No se encontraron evidencias de multas resueltas pendientes de purga.");
            return 0;
        }

        log.info("Paso 2/2 - Purgando evidencias de {} multas resueltas (>{} días).", candidatos.size(), dias);
        int totalPurgados = 0;

        for (MultaEntity multa : candidatos) {
            boolean actualizado = false;
            if (eliminarArchivoAguaSeguro(multa.getEvidenciaImagenUrl(), multa.getTenantId(), "multaId=" + multa.getId() + " (imagen)")) {
                multa.setEvidenciaImagenUrl(null);
                totalPurgados++;
                actualizado = true;
            }
            if (eliminarArchivoAguaSeguro(multa.getEvidenciaDocumentoUrl(), multa.getTenantId(), "multaId=" + multa.getId() + " (documento)")) {
                multa.setEvidenciaDocumentoUrl(null);
                totalPurgados++;
                actualizado = true;
            }
            if (actualizado) {
                multaRepository.save(multa);
            }
        }

        log.info("Culminada purga de evidencias de multas resueltas. Multas evaluadas={}, Archivos R2 eliminados={}",
                candidatos.size(), totalPurgados);
        return totalPurgados;
    }

    @Override
    @Transactional
    public int purgarFacturasCajaAntiguas(int diasRetencionFacturas) {
        int dias = Math.max(1, diasRetencionFacturas);
        OffsetDateTime fechaLimite = OffsetDateTime.now().minusDays(dias);

        log.debug("Paso 1/2 - Buscando facturas de caja/egresos anteriores a {}", fechaLimite);
        List<MovimientoCajaCondominioEntity> candidatos = movimientoCajaCondominioRepository
                .findMovimientosConFacturasAntiguas(fechaLimite);

        if (candidatos.isEmpty()) {
            log.debug("No se encontraron facturas de caja/egresos pendientes de purga.");
            return 0;
        }

        log.info("Paso 2/2 - Purgando facturas de {} movimientos de caja (>{} días).", candidatos.size(), dias);
        int totalPurgados = 0;

        for (MovimientoCajaCondominioEntity mov : candidatos) {
            boolean actualizado = false;
            if (eliminarArchivoAguaSeguro(mov.getFacturaPdfUrl(), mov.getTenantId(), "movimientoCajaId=" + mov.getId() + " (pdf)")) {
                mov.setFacturaPdfUrl(null);
                totalPurgados++;
                actualizado = true;
            }
            if (eliminarArchivoAguaSeguro(mov.getFacturaXmlUrl(), mov.getTenantId(), "movimientoCajaId=" + mov.getId() + " (xml)")) {
                mov.setFacturaXmlUrl(null);
                totalPurgados++;
                actualizado = true;
            }
            if (actualizado) {
                movimientoCajaCondominioRepository.save(mov);
            }
        }

        log.info("Culminada purga de facturas de caja/egresos. Movimientos evaluados={}, Archivos R2 eliminados={}",
                candidatos.size(), totalPurgados);
        return totalPurgados;
    }

    /**
     * Elimina de R2 un archivo asociado al módulo de agua tolerando fallos puntuales por registro
     * para no abortar el lote nocturno completo.
     */
    private boolean eliminarArchivoAguaSeguro(String url, String tenantId, String referencia) {
        if (url == null || url.isBlank()) {
            return false;
        }
        try {
            fileStorageService.deleteFileByUrl(url, true, tenantId, "SYSTEM_CLEANUP", "127.0.0.1");
            return true;
        } catch (Exception e) {
            log.warn("Fallo al purgar evidencia de agua ({}) url={}: {}", referencia, url, e.getMessage());
            return false;
        }
    }
}
