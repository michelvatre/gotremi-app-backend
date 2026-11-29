package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "DTO para solicitar la condonación o perdón de recargos por morosidad sobre un cargo")
public record CondonarRecargoRequestDTO(

        @NotBlank(message = "El motivo de la condonación es obligatorio.")
        @Size(max = 500, message = "El motivo no puede exceder 500 caracteres.")
        @Schema(description = "Justificación o acuerdo por el cual se perdona el recargo", example = "Acuerdo de asamblea ordinaria de condóminos - Acta No. 42")
        String motivo
) {}
