package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

@Schema(description = "DTO para registrar una devolución o reembolso de saldo a favor al condómino")
public record SaldoDevolucionRequestDTO(

        @NotNull(message = "El identificador de la casa es obligatorio.")
        @Schema(description = "UUID de la casa a la que se le reembolsa el saldo a favor")
        UUID casaId,

        @NotNull(message = "El monto a devolver es obligatorio.")
        @DecimalMin(value = "0.01", message = "El monto de la devolución debe ser estrictamente mayor a cero.")
        @Digits(integer = 10, fraction = 2, message = "Formato numérico inválido.")
        @Schema(description = "Monto a devolver o transferir de vuelta al propietario", example = "1500.00")
        BigDecimal monto,

        @NotBlank(message = "El motivo de la devolución es obligatorio.")
        @Size(min = 10, max = 255, message = "El motivo debe tener entre 10 y 255 caracteres.")
        @Schema(description = "Motivo o justificación documentada del reembolso", example = "Reembolso de saldo a favor por venta y entrega de inmueble")
        String motivo,

        @Schema(description = "Vía por la que se entregó el dinero (TRANSFERENCIA_SPEI, CHEQUE, EFECTIVO)", example = "TRANSFERENCIA_SPEI")
        String metodoDevolucion,

        @Schema(description = "Referencia interbancaria o folio de cheque", example = "SPEI-78192031")
        String referencia,

        @Schema(description = "URL del comprobante de transferencia bancaria de la devolución")
        String comprobanteUrl
) {}
