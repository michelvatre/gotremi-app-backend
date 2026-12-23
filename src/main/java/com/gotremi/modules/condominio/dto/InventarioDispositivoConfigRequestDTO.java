package com.gotremi.modules.condominio.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InventarioDispositivoConfigRequestDTO(
        @NotNull(message = "El umbral mínimo de alerta es obligatorio")
        @Min(value = 0, message = "El umbral mínimo de alerta no puede ser negativo")
        Integer stockMinimoAlerta,

        @NotNull(message = "Debe indicar si se controla el stock para este tipo de dispositivo")
        Boolean controlarStock,

        Boolean activo,

        @Size(max = 500, message = "Las notas no deben exceder 500 caracteres")
        String notas
) {
}
