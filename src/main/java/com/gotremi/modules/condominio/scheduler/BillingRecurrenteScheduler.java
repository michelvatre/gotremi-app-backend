package com.gotremi.modules.condominio.scheduler;

import com.gotremi.modules.condominio.service.EmisionAutomaticaCargosService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Slf4j
@Component
@RequiredArgsConstructor
public class BillingRecurrenteScheduler {

    private final EmisionAutomaticaCargosService emisionAutomaticaService;

    /**
     * Tarea programada diaria: corre a las 02:00 AM (parametrizable en application.yml).
     */
    @Scheduled(cron = "${condominio.billing.cron:0 0 2 * * *}")
    @SchedulerLock(name = "billing_recurrente", lockAtMostFor = "25m", lockAtLeastFor = "2m")
    public void ejecutarEmisionRecurrenteProgramada() {
        log.info("⏰ [Scheduler Billing] Disparando escáner programado de cuotas y cargos recurrentes.");
        try {
            int total = emisionAutomaticaService.reconciliarYEmitirCargosRecurrentes(LocalDate.now(), null);
            log.info("⏰ [Scheduler Billing] Finalizado. {} cargos emitidos.", total);
        } catch (Exception e) {
            log.error("❌ [Scheduler Billing] Error durante la ejecución programada de cargos: {}", e.getMessage(), e);
        }
    }

    /**
     * Auto-recuperación (Catch-up) al iniciar la aplicación:
     * Si el servidor estuvo apagado durante la hora programada, evalúa y emite las cuotas pendientes del período.
     */
    @EventListener(ApplicationReadyEvent.class)
    @SchedulerLock(name = "billing_recurrente", lockAtMostFor = "25m", lockAtLeastFor = "2m")
    public void ejecutarCatchUpAlIniciarServidor() {
        log.info("🚀 [Startup Billing Catch-Up] Verificando consistencia de cargos recurrentes del período actual...");
        try {
            int total = emisionAutomaticaService.reconciliarYEmitirCargosRecurrentes(LocalDate.now(), null);
            log.info("🚀 [Startup Billing Catch-Up] Verificación completada. {} cargos regularizados.", total);
        } catch (Exception e) {
            log.error("⚠️ [Startup Billing Catch-Up] No se pudo completar el catch-up inicial: {}", e.getMessage(), e);
        }
    }
}
