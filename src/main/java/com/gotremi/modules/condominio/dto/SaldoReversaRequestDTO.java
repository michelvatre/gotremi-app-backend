package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "DTO para solicitar la reversa y anulación contable de un abono previo")
public record SaldoReversaRequestDTO(

        @NotBlank(message = "El motivo de la reversa es obligatorio.")
        @Size(min = 10, max = 255, message = "El motivo de la reversa debe tener entre 10 y 255 caracteres.")
        @Schema(description = "Justificación administrativa u operativa obligatoria de la anulación", example = "Reversa por captura de pago en casa equivocada (era para Casa 21)")
        String motivo,

        @Schema(description = "URL o identificador de evidencia o documento de autorización", example = "https://storage.gotremi.com/condominio/docs/reversa-oficio-01.pdf")
        String comprobanteUrl
) {}
