package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Solicitud para recalcular lecturas de agua en BORRADOR de un período con la tarifa activa vigente")
public record RecalculoBorradoresAguaRequestDTO(

        @NotNull(message = "El año del período es obligatorio.")
        @Min(value = 2020, message = "Año inválido.")
        @Max(value = 2100, message = "Año fuera de rango.")
        @Schema(description = "Año del período a recalcular", example = "2026")
        Integer periodoAnio,

        @NotNull(message = "El mes del período es obligatorio.")
        @Min(value = 1, message = "El mes debe estar entre 1 y 12.")
        @Max(value = 12, message = "El mes debe estar entre 1 y 12.")
        @Schema(description = "Mes del período a recalcular", example = "12")
        Integer periodoMes
) {
}
