package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

@Schema(description = "Solicitud para aprobar y facturar en bloque las lecturas de agua de un período")
public record AprobacionLecturasPeriodoRequestDTO(

        @NotNull(message = "El año del período es obligatorio.")
        @Min(value = 2020, message = "Año inválido.")
        @Max(value = 2100, message = "Año fuera de rango.")
        @Schema(description = "Año del período a aprobar", example = "2026")
        Integer periodoAnio,

        @NotNull(message = "El mes del período es obligatorio.")
        @Min(value = 1, message = "El mes debe estar entre 1 y 12.")
        @Max(value = 12, message = "El mes debe estar entre 1 y 12.")
        @Schema(description = "Mes del período a aprobar", example = "10")
        Integer periodoMes,

        @Min(value = 1, message = "Los días de vencimiento deben ser al menos 1.")
        @Schema(description = "Días naturales otorgados a los residentes para pagar sin recargo", defaultValue = "15", example = "15")
        Integer diasParaVencimiento,

        @Schema(description = "Fecha de emisión del cargo (si no se envía se toma hoy)", example = "2026-10-01")
        LocalDate fechaEmision,

        @Schema(description = "Si es true, permite aprobar aun si faltan casas por capturar", defaultValue = "false")
        Boolean permitirAprobacionParcial,

        @Schema(description = "Si es true, aprueba las lecturas solo como registro histórico/gráficas sin generar CargoCasa ni cobrar a residentes", defaultValue = "false")
        Boolean soloRegistroHistorico
) {
    public AprobacionLecturasPeriodoRequestDTO(
            Integer periodoAnio,
            Integer periodoMes,
            Integer diasParaVencimiento,
            LocalDate fechaEmision,
            Boolean permitirAprobacionParcial
    ) {
        this(periodoAnio, periodoMes, diasParaVencimiento, fechaEmision, permitirAprobacionParcial, false);
    }

    public Integer getDiasParaVencimiento() {
        return diasParaVencimiento != null ? diasParaVencimiento : 15;
    }
}
