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
     * formalmente a ningún cargo ni sanción.
     *
     * @param horasAntiguedad Antigüedad mínima en horas de los archivos sin asociar
     * @return Total de archivos huérfanos purgados física y lógicamente
     */
    int purgarArchivosFantasmaSinReferencia(int horasAntiguedad);
}
