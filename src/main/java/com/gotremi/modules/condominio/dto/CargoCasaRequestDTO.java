package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.TipoCargo;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "DTO para emisión manual o específica de un cargo a una casa")
public record CargoCasaRequestDTO(

        @NotNull(message = "El identificador de la casa es obligatorio.")
        @Schema(description = "UUID de la casa a la que se emite el cargo")
        UUID casaId,

        @Schema(description = "UUID opcional del concepto en el catálogo. Si se envía, se infieren tipo de cargo, concepto base, monto y vencimiento.")
        UUID conceptoId,

        @Schema(description = "Tipo de cuenta por cobrar (requerido si no se especifica conceptoId)", example = "MTTO")
        TipoCargo tipoCargo,

        @Schema(description = "UUID de referencia opcional (ej. id de lectura de agua, multa o amenidad)")
        UUID idReferencia,

        @Size(max = 255, message = "El concepto no debe superar 255 caracteres.")
        @Schema(description = "Descripción detallada del cargo (opcional si se especifica conceptoId)", example = "Mantenimiento ordinario mes de Octubre 2026")
        String concepto,

        @Schema(description = "Año del período fiscal", example = "2026")
        Integer periodoAnio,

        @Schema(description = "Mes del período fiscal (1-12)", example = "10")
        Integer periodoMes,

        @DecimalMin(value = "0.01", message = "El monto original debe ser mayor a cero.")
        @Digits(integer = 10, fraction = 2, message = "Formato numérico inválido para el monto original.")
        @Schema(description = "Monto monetario base (requerido si conceptoId es null o si el concepto tiene monto editable)", example = "1200.00")
        BigDecimal montoOriginal,

        @DecimalMin(value = "0.00", message = "El monto de descuento no puede ser negativo.")
        @Digits(integer = 10, fraction = 2, message = "Formato numérico inválido para el descuento.")
        @Schema(description = "Descuento aplicable", example = "0.00")
        BigDecimal montoDescuento,

        @Schema(description = "Fecha de emisión del cargo", example = "2026-10-01")
        LocalDate fechaEmision,

        @Schema(description = "Fecha límite de pago sin recargos (opcional si se especifica conceptoId)", example = "2026-10-10")
        LocalDate fechaVencimiento,

        @Size(max = 1000, message = "La URL de evidencia no puede superar 1000 caracteres.")
        @Schema(description = "URL pública en Cloudflare R2 de la foto o video de evidencia que sustenta el cargo (opcional)", example = "https://pub-xxxx.r2.dev/tenants/condo-1/EVIDENCIAS_CARGO/foto_porton.jpg")
        String evidenciaUrl
) {
        public CargoCasaRequestDTO(
                UUID casaId,
                UUID conceptoId,
                TipoCargo tipoCargo,
                UUID idReferencia,
                String concepto,
                Integer periodoAnio,
                Integer periodoMes,
                BigDecimal montoOriginal,
                BigDecimal montoDescuento,
                LocalDate fechaEmision,
                LocalDate fechaVencimiento
        ) {
                this(casaId, conceptoId, tipoCargo, idReferencia, concepto, periodoAnio, periodoMes, montoOriginal, montoDescuento, fechaEmision, fechaVencimiento, null);
        }

        public CargoCasaRequestDTO(
                UUID casaId,
                TipoCargo tipoCargo,
                UUID idReferencia,
                String concepto,
                Integer periodoAnio,
                Integer periodoMes,
                BigDecimal montoOriginal,
                BigDecimal montoDescuento,
                LocalDate fechaEmision,
                LocalDate fechaVencimiento
        ) {
                this(casaId, null, tipoCargo, idReferencia, concepto, periodoAnio, periodoMes, montoOriginal, montoDescuento, fechaEmision, fechaVencimiento, null);
        }
}
