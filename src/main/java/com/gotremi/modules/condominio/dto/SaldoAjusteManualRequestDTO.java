package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.TipoAjusteSaldo;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

@Schema(description = "DTO para registrar un ajuste contable manual de saldo a favor (crédito o débito)")
public record SaldoAjusteManualRequestDTO(

        @NotNull(message = "El identificador de la casa es obligatorio.")
        @Schema(description = "UUID de la casa")
        UUID casaId,

        @NotNull(message = "El tipo de ajuste es obligatorio.")
        @Schema(description = "Tipo de ajuste: CREDITO_A_FAVOR (bonificación/incremento) o DEBITO_A_CARGO (descuento/reducción)")
        TipoAjusteSaldo tipoAjuste,

        @NotNull(message = "El monto del ajuste es obligatorio.")
        @DecimalMin(value = "0.01", message = "El monto del ajuste debe ser mayor a cero.")
        @Digits(integer = 10, fraction = 2, message = "Formato numérico inválido.")
        @Schema(description = "Monto del ajuste", example = "500.00")
        BigDecimal monto,

        @NotBlank(message = "El motivo del ajuste es obligatorio.")
        @Size(min = 10, max = 255, message = "El motivo debe tener entre 10 y 255 caracteres.")
        @Schema(description = "Justificación del ajuste contable acordado", example = "Bonificación por pronto pago acordada en asamblea ordinaria")
        String motivo,

        @Schema(description = "URL del comprobante o minuta de asamblea")
        String comprobanteUrl
) {}
