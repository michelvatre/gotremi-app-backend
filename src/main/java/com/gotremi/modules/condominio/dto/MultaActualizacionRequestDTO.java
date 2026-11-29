package com.gotremi.modules.condominio.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MultaActualizacionRequestDTO {

    @NotBlank(message = "La categoría de la infracción es obligatoria")
    @Size(max = 50, message = "La categoría no debe exceder 50 caracteres")
    private String categoriaMulta;

    @NotBlank(message = "El motivo detallado de la sanción es obligatorio")
    private String motivo;

    @NotNull(message = "El monto de la multa es obligatorio")
    @DecimalMin(value = "0.01", message = "El monto debe ser estrictamente positivo")
    @Digits(integer = 10, fraction = 2, message = "Máximo 2 decimales para el monto")
    private BigDecimal monto;

    @NotNull(message = "La fecha y hora de la incidencia es obligatoria")
    private OffsetDateTime fechaIncidencia;

    @NotBlank(message = "La evidencia fotográfica de la infracción es obligatoria")
    private String evidenciaImagenUrl;

    private String evidenciaDocumentoUrl;
}
