package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

@Schema(description = "DTO para configurar o actualizar reglas de recargo y morosidad")
public record ReglaMorosidadRequestDTO(

        @Schema(description = "UUID de la casa específica (opcional; null para regla global del tenant)")
        UUID casaId,

        @NotNull(message = "El porcentaje de recargo es obligatorio.")
        @DecimalMin(value = "0.00", message = "El porcentaje no puede ser negativo.")
        @DecimalMax(value = "100.00", message = "El porcentaje no puede superar 100%.")
        @Digits(integer = 3, fraction = 2, message = "Formato de porcentaje inválido.")
        @Schema(description = "Porcentaje de recargo mensual sobre saldo vencido", example = "5.00")
        BigDecimal porcentajeRecargoMensual,

        @DecimalMin(value = "0.00", message = "El monto fijo no puede ser negativo.")
        @Digits(integer = 10, fraction = 2, message = "Formato de monto inválido.")
        @Schema(description = "Monto fijo de penalización complementaria", example = "50.00")
        BigDecimal montoFijoRecargo,

        @NotNull(message = "Los días de gracia son obligatorios.")
        @Min(value = 0, message = "Los días de gracia no pueden ser negativos.")
        @Max(value = 60, message = "Los días de gracia no pueden exceder 60 días.")
        @Schema(description = "Días de gracia posteriores al vencimiento antes de aplicar recargos", example = "10")
        Integer diasGracia,

        @Schema(description = "Tipo de cálculo (PORCENTAJE_SALDO o MONTO_FIJO)", example = "PORCENTAJE_SALDO")
        String tipoCalculo,

        @Schema(description = "Indica si se aplica de forma automatizada", example = "true")
        Boolean aplicaRecargoAutomatico,

        @Size(max = 500, message = "El motivo no puede exceder 500 caracteres.")
        @Schema(description = "Motivo de la personalización para esta casa", example = "Convenio acordado en asamblea")
        String motivoPersonalizacion,

        @Schema(description = "Estatus activo/inactivo de la regla", example = "true")
        Boolean activo
) {}
