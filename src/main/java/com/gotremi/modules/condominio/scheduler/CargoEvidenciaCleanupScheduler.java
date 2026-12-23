package com.gotremi.modules.condominio.scheduler;

import com.gotremi.core.storage.service.FileStorageService;
import com.gotremi.modules.condominio.service.CargoEvidenciaCleanupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class CargoEvidenciaCleanupScheduler {

    private final CargoEvidenciaCleanupService cargoEvidenciaCleanupService;
    private final FileStorageService fileStorageService;

    @Value("${condominio.cargos.evidencia.dias-retencion-pagados:30}")
    private int diasRetencionPagados;

    @Value("${condominio.cargos.evidencia.horas-tolerancia-fantasma:24}")
    private int horasToleranciaFantasma;

    @Value("${condominio.agua.evidencia.dias-retencion-pagados:60}")
    private int diasRetencionAguaPagados;

    @Value("${condominio.agua.evidencia.dias-retencion-no-pagados:180}")
    private int diasRetencionAguaNoPagados;

    @Value("${condominio.agua.evidencia.dias-retencion-macro:180}")
    private int diasRetencionAguaMacro;

    @Value("${condominio.pagos.evidencia.dias-retencion-conciliados:180}")
    private int diasRetencionPagosOffline;

    @Value("${condominio.multas.evidencia.dias-retencion-resueltas:30}")
    private int diasRetencionMultasResueltas;

    @Value("${condominio.caja.evidencia.dias-retencion-facturas:540}")
    private int diasRetencionFacturasCaja;

    @Value("${condominio.storage.pending-upload.horas-tolerancia:2}")
    private int horasToleranciaPendingUploads;

    /**
     * Tarea programada diaria: corre a las 03:00 AM (parametrizable en application.yml).
     */
    @Scheduled(cron = "${condominio.cargos.evidencia-cleanup.cron:0 0 3 * * *}")
    @SchedulerLock(name = "cargo_evidencia_cleanup", lockAtMostFor = "25m", lockAtLeastFor = "2m")
    public void ejecutarLimpiezaProgramadaEvidencias() {
        log.info("⏰ [Scheduler Limpieza Evidencias] Iniciando escáner programado de archivos en storage R2.");

        try {
            int purgadosPagados = cargoEvidenciaCleanupService.purgarEvidenciasCargosPagadosAntiguos(diasRetencionPagados);
            int purgadosAgua = cargoEvidenciaCleanupService.purgarEvidenciasAguaAntiguas(
                    diasRetencionAguaPagados, diasRetencionAguaNoPagados, diasRetencionAguaMacro);
            int purgadosPagosOffline = cargoEvidenciaCleanupService.purgarEvidenciasPagosOfflineAntiguos(diasRetencionPagosOffline);
            int purgadosMultas = cargoEvidenciaCleanupService.purgarEvidenciasMultasResueltasAntiguas(diasRetencionMultasResueltas);
            int purgadosCaja = cargoEvidenciaCleanupService.purgarFacturasCajaAntiguas(diasRetencionFacturasCaja);
            int purgadosPendingUploads = fileStorageService.purgeExpiredPendingUploads(horasToleranciaPendingUploads);
            int purgadosFantasmas = cargoEvidenciaCleanupService.purgarArchivosFantasmaSinReferencia(horasToleranciaFantasma);

            log.info("⏰ [Scheduler Limpieza Evidencias] Tarea finalizada exitosamente. Evidencias cargos={}, Evidencias multas={}, Evidencias agua={}, Comprobantes pagos={}, Facturas caja={}, Cargas PENDING expiradas={}, Archivos fantasma={}",
                    purgadosPagados, purgadosMultas, purgadosAgua, purgadosPagosOffline, purgadosCaja, purgadosPendingUploads, purgadosFantasmas);
        } catch (Exception e) {
            log.error("❌ [Scheduler Limpieza Evidencias] Error durante la purga programada de evidencias: {}", e.getMessage(), e);
        }
    }
}
