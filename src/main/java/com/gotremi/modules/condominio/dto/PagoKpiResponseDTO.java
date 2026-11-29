package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Resumen de indicadores clave (KPIs) globales de transacciones de pago por condominio y filtros aplicados")
public record PagoKpiResponseDTO(

        @Schema(description = "Suma monetaria de montoTotal donde estatusPago = APROBADO", example = "48500.00")
        BigDecimal totalRecaudado,

        @Schema(description = "Conteo de pagos con estatusPago = APROBADO", example = "32")
        Long countAprobados,

        @Schema(description = "Suma monetaria de montoTotal donde estatusPago = PENDIENTE_CONCILIACION", example = "3900.00")
        BigDecimal totalPorConciliar,

        @Schema(description = "Conteo de pagos con estatusPago = PENDIENTE_CONCILIACION", example = "3")
        Long countPorConciliar,

        @Schema(description = "Suma monetaria de montoTotal donde estatusPago = APROBADO y metodoPago = MERCADO_PAGO", example = "31200.00")
        BigDecimal totalMercadoPago,

        @Schema(description = "Conteo de pagos con estatusPago = APROBADO y metodoPago = MERCADO_PAGO", example = "21")
        Long countMercadoPago,

        @Schema(description = "Suma monetaria de montoTotal donde estatusPago = RECHAZADO", example = "1500.00")
        BigDecimal totalRechazado,

        @Schema(description = "Conteo de pagos con estatusPago = RECHAZADO", example = "2")
        Long countRechazados,

        @Schema(description = "Conteo total de registros de pago que cumplen el filtro", example = "37")
        Long totalTransacciones
) {
    public PagoKpiResponseDTO {
        totalRecaudado = totalRecaudado != null ? totalRecaudado : BigDecimal.ZERO;
        countAprobados = countAprobados != null ? countAprobados : 0L;
        totalPorConciliar = totalPorConciliar != null ? totalPorConciliar : BigDecimal.ZERO;
        countPorConciliar = countPorConciliar != null ? countPorConciliar : 0L;
        totalMercadoPago = totalMercadoPago != null ? totalMercadoPago : BigDecimal.ZERO;
        countMercadoPago = countMercadoPago != null ? countMercadoPago : 0L;
        totalRechazado = totalRechazado != null ? totalRechazado : BigDecimal.ZERO;
        countRechazados = countRechazados != null ? countRechazados : 0L;
        totalTransacciones = totalTransacciones != null ? totalTransacciones : 0L;
    }

    public static PagoKpiResponseDTO empty() {
        return new PagoKpiResponseDTO(
                BigDecimal.ZERO,
                0L,
                BigDecimal.ZERO,
                0L,
                BigDecimal.ZERO,
                0L,
                BigDecimal.ZERO,
                0L,
                0L
        );
    }
}
