package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Resumen de indicadores clave de cobranza y finanzas (KPIs) por período y filtros")
public record CargoKpiResponseDTO(

        @Schema(description = "Monto monetario total facturado/emitido en el período", example = "200.00")
        BigDecimal totalEmitido,

        @Schema(description = "Monto monetario pendiente de cobro vigente dentro de plazo", example = "200.00")
        BigDecimal totalPendiente,

        @Schema(description = "Monto monetario en cartera vencida (plazo límite expirado)", example = "0.00")
        BigDecimal totalVencido,

        @Schema(description = "Monto monetario total recaudado / cobrado", example = "0.00")
        BigDecimal totalRecaudado,

        @Schema(description = "Número total de cargos evaluados en el período", example = "2")
        Long totalRegistros,

        @Schema(description = "Número de cargos con saldo pendiente vigente", example = "2")
        Long cuentasPendientes,

        @Schema(description = "Número de cargos en estatus vencido o con plazo expirado", example = "0")
        Long cuentasVencidas,

        @Schema(description = "Número de cargos totalmente liquidados", example = "0")
        Long cuentasPagadas
) {
    public CargoKpiResponseDTO {
        totalEmitido = totalEmitido != null ? totalEmitido : BigDecimal.ZERO;
        totalPendiente = totalPendiente != null ? totalPendiente : BigDecimal.ZERO;
        totalVencido = totalVencido != null ? totalVencido : BigDecimal.ZERO;
        totalRecaudado = totalRecaudado != null ? totalRecaudado : BigDecimal.ZERO;
        totalRegistros = totalRegistros != null ? totalRegistros : 0L;
        cuentasPendientes = cuentasPendientes != null ? cuentasPendientes : 0L;
        cuentasVencidas = cuentasVencidas != null ? cuentasVencidas : 0L;
        cuentasPagadas = cuentasPagadas != null ? cuentasPagadas : 0L;
    }

    public static CargoKpiResponseDTO empty() {
        return new CargoKpiResponseDTO(
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                0L,
                0L,
                0L,
                0L
        );
    }
}
