package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

@Schema(description = "DTO para registrar un abono o prepago directo a la bolsa de saldo a favor de una casa")
public record SaldoAbonoRequestDTO(

        @NotNull(message = "El identificador de la casa es obligatorio.")
        @Schema(description = "UUID de la casa que recibe el saldo a favor")
        UUID casaId,

        @NotNull(message = "El monto del abono es obligatorio.")
        @DecimalMin(value = "0.01", message = "El monto del abono debe ser mayor a cero.")
        @Digits(integer = 10, fraction = 2, message = "Formato numérico inválido.")
        @Schema(description = "Monto a abonar a la bolsa prepagada", example = "3000.00")
        BigDecimal monto,

        @NotBlank(message = "El motivo del abono es obligatorio.")
        @Size(min = 3, max = 255, message = "El motivo debe tener entre 3 y 255 caracteres.")
        @Schema(description = "Motivo o procedencia del abono", example = "Recarga anticipada cuotas de fin de año")
        String motivo,

        @Schema(description = "UUID del pago asociado si provino de una pasarela o transferencia")
        UUID pagoId
) {}
