package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Resumen mensual de pagos para visualización gráfica")
public record HistorialPagoMesDTO(
        @Schema(description = "Número del mes (1-12)", example = "9")
        int mes,

        @Schema(description = "Nombre corto o completo del mes", example = "Septiembre")
        String nombreMes,

        @Schema(description = "Monto total pagado en el mes", example = "1500.00")
        BigDecimal montoPagado,

        @Schema(description = "Cantidad de pagos conciliados", example = "2")
        int numeroPagos
) {}
