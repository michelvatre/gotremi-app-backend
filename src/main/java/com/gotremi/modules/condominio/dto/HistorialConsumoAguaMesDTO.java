package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Resumen mensual de consumo de agua potable para gráficas")
public record HistorialConsumoAguaMesDTO(
        @Schema(description = "Año del período", example = "2026")
        int anio,

        @Schema(description = "Mes del período (1-12)", example = "9")
        int mes,

        @Schema(description = "Nombre del mes", example = "Septiembre")
        String nombreMes,

        @Schema(description = "Metros cúbicos consumidos", example = "18.50")
        BigDecimal metrosCubicos,

        @Schema(description = "Monto facturado en pesos", example = "350.00")
        BigDecimal montoFacturado
) {}
