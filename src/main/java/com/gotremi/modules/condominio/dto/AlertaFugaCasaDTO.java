package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Evaluación automática de anomalías de consumo hidráulico o posible fuga interna en la vivienda")
public record AlertaFugaCasaDTO(
        @Schema(description = "True cuando se detecta incremento anormal compatible con fuga", example = "true")
        boolean posibleFuga,

        @Schema(description = "Nivel de alerta: SIN_DATOS, NORMAL, ATENCION, POSIBLE_FUGA", example = "POSIBLE_FUGA")
        String nivelAlerta,

        @Schema(description = "Consumo del último período aprobado en m3", example = "22.50")
        BigDecimal consumoUltimoMesM3,

        @Schema(description = "Etiqueta del último período evaluado (MM/YYYY)", example = "12/2026")
        String periodoUltimoMes,

        @Schema(description = "Promedio histórico previo de la vivienda en m3", example = "11.00")
        BigDecimal promedioHistoricoM3,

        @Schema(description = "Porcentaje de variación respecto al promedio histórico", example = "104.55")
        BigDecimal porcentajeVariacion,

        @Schema(description = "Mensaje descriptivo accionable para el residente")
        String mensaje
) {}
