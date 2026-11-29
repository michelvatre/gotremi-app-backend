package com.gotremi.modules.condominio.dto;

import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MacroLecturaRequestDTO {

    @NotNull(message = "El año del período es obligatorio")
    @Min(value = 2020, message = "El año debe ser a partir de 2020")
    @Max(value = 2100, message = "El año no puede exceder 2100")
    private Integer periodoAnio;

    @NotNull(message = "El mes del período es obligatorio")
    @Min(value = 1, message = "El mes debe estar entre 1 y 12")
    @Max(value = 12, message = "El mes debe estar entre 1 y 12")
    private Integer periodoMes;

    @NotNull(message = "La fecha de toma de lectura es obligatoria")
    private LocalDate fechaLectura;

    @NotNull(message = "La lectura anterior en m3 es obligatoria")
    @DecimalMin(value = "0.00", message = "La lectura anterior no puede ser negativa")
    @Digits(integer = 10, fraction = 2, message = "Máximo 2 decimales para la lectura")
    private BigDecimal lecturaAnteriorM3;

    @NotNull(message = "La lectura actual en m3 es obligatoria")
    @DecimalMin(value = "0.00", message = "La lectura actual no puede ser negativa")
    @Digits(integer = 10, fraction = 2, message = "Máximo 2 decimales para la lectura")
    private BigDecimal lecturaActualM3;

    @NotNull(message = "El monto facturado en el recibo oficial es obligatorio")
    @DecimalMin(value = "0.00", message = "El monto del recibo no puede ser negativo")
    @Digits(integer = 10, fraction = 2, message = "Máximo 2 decimales para el monto")
    private BigDecimal montoReciboOficial;

    @NotBlank(message = "La fotografía de evidencia del macro-medidor es obligatoria")
    private String fotoMacroMedidorUrl;

    private String fotoReciboOficialUrl;
}
