package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Flujo de caja comparativo mensual de ingresos y egresos para gráficas")
public record FlujoCajaMesDTO(
        @Schema(description = "Número del mes (1-12)", example = "9")
        int mes,

        @Schema(description = "Nombre del mes", example = "Septiembre")
        String nombreMes,

        @Schema(description = "Total de ingresos / cobranza en el mes", example = "85000.00")
        BigDecimal ingresos,

        @Schema(description = "Total de egresos operativos y de mantenimiento en el mes", example = "62000.00")
        BigDecimal egresos,

        @Schema(description = "Balance neto del mes (Ingresos - Egresos)", example = "23000.00")
        BigDecimal balanceNeto
) {}
