package com.gotremi.modules.condominio.service;

import java.time.LocalDate;

public interface EmisionAutomaticaCargosService {

    /**
     * Ejecuta el escáner de reconciliación idempotente para emitir cargos de conceptos recurrentes
     * (mantenimiento mensual, anual, bimestral) según los parámetros del catálogo.
     *
     * @param fechaReferencia Fecha base de evaluación (ej. hoy).
     * @param tenantIdFiltro Tenant específico opcional, o null para procesar todos los condominios activos.
     * @return Total de cargos emitidos.
     */
    int reconciliarYEmitirCargosRecurrentes(LocalDate fechaReferencia, String tenantIdFiltro);
}
