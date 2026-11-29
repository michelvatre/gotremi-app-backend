package com.gotremi.modules.condominio.scheduler;

import com.gotremi.modules.condominio.service.CargoEvidenciaCleanupService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class CargoEvidenciaCleanupScheduler {

    private final CargoEvidenciaCleanupService cargoEvidenciaCleanupService;

    @Value("${condominio.cargos.evidencia.dias-retencion-pagados:30}")
    private int diasRetencionPagados;

    @Value("${condominio.cargos.evidencia.horas-tolerancia-fantasma:24}")
    private int horasToleranciaFantasma;

    /**
     * Tarea programada diaria: corre a las 03:00 AM (parametrizable en application.yml).
     */
    @Scheduled(cron = "${condominio.cargos.evidencia-cleanup.cron:0 0 3 * * *}")
    public void ejecutarLimpiezaProgramadaEvidencias() {
        log.info("⏰ [Scheduler Limpieza Evidencias] Iniciando escáner programado de archivos en storage R2.");

        try {
            int purgadosPagados = cargoEvidenciaCleanupService.purgarEvidenciasCargosPagadosAntiguos(diasRetencionPagados);
            int purgadosFantasmas = cargoEvidenciaCleanupService.purgarArchivosFantasmaSinReferencia(horasToleranciaFantasma);

            log.info("⏰ [Scheduler Limpieza Evidencias] Tarea finalizada exitosamente. Evidencias pagadas purgadas={}, Archivos fantasma purgados={}",
                    purgadosPagados, purgadosFantasmas);
        } catch (Exception e) {
            log.error("❌ [Scheduler Limpieza Evidencias] Error durante la purga programada de evidencias: {}", e.getMessage(), e);
        }
    }
}
