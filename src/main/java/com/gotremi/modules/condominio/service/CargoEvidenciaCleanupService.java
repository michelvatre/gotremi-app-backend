package com.gotremi.modules.condominio.service;

/**
 * Servicio para gestión del ciclo de vida y purga higiénica de evidencias multimedia
 * en Cloudflare R2 asociadas a cargos y sanciones.
 */
public interface CargoEvidenciaCleanupService {

    /**
     * Purga archivos de evidencia en R2 para aquellos cargos que fueron totalmente
     * liquidados (estatus PAGADO) hace más de N días (por defecto 30 días).
     *
     * @param diasAntiguedad Antigüedad mínima en días tras el pago completo
     * @return Total de archivos de evidencia eliminados del bucket
     */
    int purgarEvidenciasCargosPagadosAntiguos(int diasAntiguedad);

    /**
     * Detecta y purga archivos huérfanos o "fantasmas" en R2 que fueron cargados al módulo
     * de evidencias hace más de N horas (por defecto 24h) pero nunca fueron vinculados
     * formalmente a ningún cargo, sanción ni lectura de agua.
     *
     * @param horasAntiguedad Antigüedad mínima en horas de los archivos sin asociar
     * @return Total de archivos huérfanos purgados física y lógicamente
     */
    int purgarArchivosFantasmaSinReferencia(int horasAntiguedad);

    /**
     * Purga fotografías y comprobantes en R2 de lecturas de agua y macro-medidor según
     * su estado financiero: menor retención en lecturas ya liquidadas o áreas comunes aprobadas,
     * y mayor retención en lecturas pendientes/vencidas y macro-medidor.
     *
     * @param diasRetencionPagados   Días desde el pago completo (o aprobación en áreas comunes)
     * @param diasRetencionNoPagados Días desde la creación cuando la lectura no ha sido liquidada
     * @param diasRetencionMacro     Días desde la creación para fotos/recibos del macro-medidor
     * @return Total de archivos multimedia eliminados de R2
     */
    int purgarEvidenciasAguaAntiguas(int diasRetencionPagados, int diasRetencionNoPagados, int diasRetencionMacro);

    /**
     * Purga comprobantes en R2 de pagos offline ya conciliados (APROBADO o RECHAZADO)
     * cuya antigüedad supera los días de retención configurados (por defecto 180 días).
     *
     * @param diasRetencionConciliados Días desde la conciliación o última actualización del pago
     * @return Total de comprobantes eliminados de R2
     */
    int purgarEvidenciasPagosOfflineAntiguos(int diasRetencionConciliados);

    /**
     * Purga evidencias fotográficas y documentales en R2 de multas ya resueltas
     * (PAGADA, CANCELADA o CONDONADA) cuya antigüedad supera los días configurados (por defecto 30 días).
     *
     * @param diasRetencionResueltas Días desde el pago completo o resolución de la multa
     * @return Total de archivos eliminados de R2
     */
    int purgarEvidenciasMultasResueltasAntiguas(int diasRetencionResueltas);

    /**
     * Purga facturas PDF y XML en R2 de movimientos de caja/egresos cuya antigüedad
     * supera los días configurados (por defecto 540 días: año fiscal + 6 meses).
     *
     * @param diasRetencionFacturas Días desde la fecha del movimiento
     * @return Total de archivos eliminados de R2
     */
    int purgarFacturasCajaAntiguas(int diasRetencionFacturas);
}
