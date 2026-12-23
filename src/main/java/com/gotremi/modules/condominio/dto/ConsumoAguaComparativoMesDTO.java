package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Serie mensual comparativa de consumo de agua de la vivienda (año actual vs año anterior)")
public record ConsumoAguaComparativoMesDTO(
        @Schema(description = "Número del mes (1-12)", example = "11")
        int mes,

        @Schema(description = "Nombre abreviado del mes", example = "NOV")
        String nombreMes,

        @Schema(description = "Consumo en m3 en el mismo mes del año anterior", example = "9.50")
        BigDecimal consumoAnioAnteriorM3,

        @Schema(description = "Consumo en m3 en el año consultado", example = "12.40")
        BigDecimal consumoAnioActualM3,

        @Schema(description = "Importe facturado en el mes del año consultado", example = "470.87")
        BigDecimal montoAnioActual
) {}
