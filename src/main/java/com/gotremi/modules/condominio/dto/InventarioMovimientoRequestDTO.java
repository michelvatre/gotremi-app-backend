package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.TipoMovimientoInventarioDispositivo;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InventarioMovimientoRequestDTO(
        @NotNull(message = "El tipo de movimiento es obligatorio")
        TipoMovimientoInventarioDispositivo tipoMovimiento,

        @NotNull(message = "La cantidad es obligatoria")
        @Min(value = 1, message = "La cantidad debe ser al menos 1")
        Integer cantidad,

        @NotBlank(message = "El motivo del movimiento es obligatorio")
        @Size(max = 500, message = "El motivo no debe exceder 500 caracteres")
        String motivo
) {
}
