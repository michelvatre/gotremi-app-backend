package com.gotremi.modules.condominio.scheduler;

import com.gotremi.modules.condominio.service.PagoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Tarea programada en segundo plano para reconciliación proactiva de pagos en pasarela (Vía 3 de la Tríada).
 *
 * Localiza transacciones en estatus INICIADO con más de 10 minutos y consulta directamente la API oficial
 * de Mercado Pago para auto-conciliar pagos huérfanos en caso de que los webhooks hayan fallado, sufrido retrasos
 * o si el residente cerró la ventana antes del redireccionamiento.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PagoReconciliacionScheduler {

    private final PagoService pagoService;

    /**
     * Se ejecuta periódicamente cada 15 minutos (parametrizable en application.yml).
     */
    @Scheduled(cron = "${condominio.pagos.reconciliacion.cron:0 */15 * * * *}")
    @SchedulerLock(name = "pago_reconciliacion", lockAtMostFor = "14m", lockAtLeastFor = "1m")
    public void ejecutarReconciliacionPagosPasarela() {
        log.info("⏰ [Scheduler Reconciliación Pagos] Iniciando escaneo proactivo de pagos huérfanos en pasarela...");
        try {
            int total = pagoService.reconciliarPagosPendientesPasarela();
            if (total > 0) {
                log.info("⏰ [Scheduler Reconciliación Pagos] Reconciliación completada. {} pagos auto-conciliados exitosamente.", total);
            } else {
                log.debug("⏰ [Scheduler Reconciliación Pagos] Escaneo completado sin pagos pendientes de auto-conciliación.");
            }
        } catch (Exception e) {
            log.error("❌ [Scheduler Reconciliación Pagos] Error durante la reconciliación programada: {}", e.getMessage(), e);
        }
    }
}
