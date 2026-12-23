package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;

@Builder
@Schema(description = "Lectura anterior sugerida para el macro-medidor central del condominio")
public record MacroLecturaAnteriorDTO(
        @Schema(description = "True si existe una lectura previa de macro-medidor")
        boolean existeAnterior,

        @Schema(description = "Lectura actual del período previo para usar como lectura anterior sugerida")
        BigDecimal lecturaAnteriorSugeridaM3,

        @Schema(description = "Período de origen de la lectura anterior (ej. 2026-11)")
        String periodoAnterior,

        @Schema(description = "Fecha de toma de la lectura anterior")
        LocalDate fechaLecturaAnterior
) {
}
