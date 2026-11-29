package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.TipoCargo;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "DTO para emisión masiva de cuotas periódicas (ej. mantenimiento mensual a todas las casas activas)")
public record CargoMasivoRequestDTO(

        @Schema(description = "UUID opcional del concepto en el catálogo para emisión masiva")
        UUID conceptoId,

        @Schema(description = "Tipo de cuota a emitir masivamente (opcional si se envía conceptoId)", example = "MTTO")
        TipoCargo tipoCargo,

        @Size(max = 255, message = "El concepto no puede exceder 255 caracteres.")
        @Schema(description = "Concepto general del cargo (opcional si se envía conceptoId)", example = "Mantenimiento ordinario Octubre 2026")
        String concepto,

        @NotNull(message = "El año del período es obligatorio.")
        @Min(value = 2020, message = "Año inválido.")
        @Max(value = 2100, message = "Año fuera de rango.")
        @Schema(description = "Año del período fiscal", example = "2026")
        Integer periodoAnio,

        @NotNull(message = "El mes del período es obligatorio.")
        @Min(value = 1, message = "El mes debe estar entre 1 y 12.")
        @Max(value = 12, message = "El mes debe estar entre 1 y 12.")
        @Schema(description = "Mes del período fiscal", example = "10")
        Integer periodoMes,

        @DecimalMin(value = "0.01", message = "El monto unitario debe ser mayor a cero.")
        @Digits(integer = 10, fraction = 2, message = "Formato numérico inválido.")
        @Schema(description = "Monto unitario de la cuota a aplicar a cada casa activa (opcional si se envía conceptoId)", example = "1200.00")
        BigDecimal montoFijoSobrescribir,

        @Schema(description = "Fecha de emisión", example = "2026-10-01")
        LocalDate fechaEmision,

        @Schema(description = "Fecha límite de pago sin recargo (opcional si se envía conceptoId)", example = "2026-10-10")
        LocalDate fechaVencimiento
) {
        public CargoMasivoRequestDTO(
                TipoCargo tipoCargo,
                String concepto,
                Integer periodoAnio,
                Integer periodoMes,
                BigDecimal montoFijoSobrescribir,
                LocalDate fechaEmision,
                LocalDate fechaVencimiento
        ) {
                this(null, tipoCargo, concepto, periodoAnio, periodoMes, montoFijoSobrescribir, fechaEmision, fechaVencimiento);
        }
}
