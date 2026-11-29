package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.TipoDispositivoAcceso;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SolicitudDispositivoRequestDTO {

    @NotNull(message = "El ID de la casa es obligatorio")
    private UUID casaId;

    @NotNull(message = "El tipo de dispositivo es obligatorio")
    private TipoDispositivoAcceso tipoDispositivo;

    @NotNull(message = "La cantidad es obligatoria")
    @Min(value = 1, message = "La cantidad mínima es 1")
    @Builder.Default
    private Integer cantidad = 1;

    @NotNull(message = "El costo unitario es obligatorio")
    @DecimalMin(value = "0.00", message = "El costo no puede ser negativo")
    @Digits(integer = 8, fraction = 2, message = "Máximo 2 decimales para el costo")
    private BigDecimal costoUnitario;

    private String motivo;
}
