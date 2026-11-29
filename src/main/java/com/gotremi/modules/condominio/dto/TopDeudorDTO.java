package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.UUID;

@Schema(description = "Resumen de unidad con mayor morosidad para gestión ejecutiva de cobranza")
public record TopDeudorDTO(
        @Schema(description = "Identificador único de la casa")
        UUID casaId,

        @Schema(description = "Número identificador de la casa", example = "Casa 402")
        String numeroCasa,

        @Schema(description = "Monto total del adeudo acumulado", example = "12450.00")
        BigDecimal totalAdeudo,

        @Schema(description = "Monto específico de cargos con vencimiento superado", example = "10500.00")
        BigDecimal saldoVencido,

        @Schema(description = "Cantidad de recibos/cargos pendientes vencidos", example = "3")
        int cargosVencidosCount
) {}
