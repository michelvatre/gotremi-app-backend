package com.gotremi.modules.condominio.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AmenidadDTO {

    private UUID id;

    @NotBlank(message = "El nombre del área común o amenidad es obligatorio (ej. Alberca, Casa Club, Cancha Pádel)")
    @Size(max = 100, message = "El nombre no debe exceder 100 caracteres")
    private String nombre;

    private String descripcion;

    @NotNull(message = "El costo de reserva es obligatorio")
    @DecimalMin(value = "0.00", message = "El costo no puede ser negativo")
    @Digits(integer = 10, fraction = 2, message = "Máximo 2 decimales para el costo")
    @Builder.Default
    private BigDecimal costoReserva = BigDecimal.ZERO;

    @NotNull(message = "El depósito en garantía es obligatorio")
    @DecimalMin(value = "0.00", message = "El depósito no puede ser negativo")
    @Digits(integer = 10, fraction = 2, message = "Máximo 2 decimales para el depósito")
    @Builder.Default
    private BigDecimal depositoGarantia = BigDecimal.ZERO;

    private Integer capacidadMaximaPersonas;

    private String reglamentoPdfUrl;

    @Builder.Default
    private Boolean activo = true;

    private OffsetDateTime updatedAt;
}
