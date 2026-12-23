package com.gotremi.modules.condominio.scheduler;

import com.gotremi.modules.condominio.service.MorosidadService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class MorosidadScheduler {

    private final MorosidadService morosidadService;

    /**
     * Tarea programada diaria: corre a las 02:30 AM (parametrizable en application.yml)
     * para evaluar cargos vencidos y aplicar recargos automáticos de morosidad.
     */
    @Scheduled(cron = "${condominio.morosidad.cron:0 30 2 * * *}")
    @SchedulerLock(name = "morosidad_diaria", lockAtMostFor = "25m", lockAtLeastFor = "2m")
    public void ejecutarMorosidadProgramada() {
        log.info("⏰ [Scheduler Morosidad] Disparando evaluación programada de cargos vencidos y recargos.");
        try {
            int total = morosidadService.aplicarRecargosMorosidadGlobal();
            log.info("⏰ [Scheduler Morosidad] Finalizado. {} recargos por morosidad aplicados.", total);
        } catch (Exception e) {
            log.error("❌ [Scheduler Morosidad] Error durante la ejecución programada de morosidad: {}", e.getMessage(), e);
        }
    }

    /**
     * Auto-recuperación (Catch-up) al iniciar la aplicación:
     * Si el servidor estuvo apagado a la hora programada, evalúa y regulariza cargos vencidos al arrancar.
     */
    @EventListener(ApplicationReadyEvent.class)
    @SchedulerLock(name = "morosidad_diaria", lockAtMostFor = "25m", lockAtLeastFor = "2m")
    public void ejecutarCatchUpAlIniciarServidor() {
        log.info("🚀 [Startup Morosidad Catch-Up] Verificando cargos vencidos pendientes de evaluación de morosidad...");
        try {
            int total = morosidadService.aplicarRecargosMorosidadGlobal();
            log.info("🚀 [Startup Morosidad Catch-Up] Verificación completada. {} recargos aplicados.", total);
        } catch (Exception e) {
            log.error("⚠️ [Startup Morosidad Catch-Up] No se pudo completar la evaluación inicial de morosidad: {}", e.getMessage(), e);
        }
    }
}

