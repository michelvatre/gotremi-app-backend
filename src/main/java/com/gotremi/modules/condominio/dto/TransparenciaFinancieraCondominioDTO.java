package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "Resumen transparente de finanzas globales del condominio visible para residentes")
public record TransparenciaFinancieraCondominioDTO(
        @Schema(description = "Saldo real acumulado disponible hoy en la caja del condominio", example = "185400.00")
        BigDecimal saldoCajaGlobal,

        @Schema(description = "Saldo acumulado disponible en cuenta bancaria del condominio", example = "181200.00")
        BigDecimal saldoBanco,

        @Schema(description = "Saldo acumulado disponible en efectivo (Caja Chica) del condominio", example = "4200.00")
        BigDecimal saldoCajaChica,

        @Schema(description = "Total de ingresos del condominio en el mes en curso", example = "62400.00")
        BigDecimal ingresosMesActual,

        @Schema(description = "Total de egresos y gastos del condominio en el mes en curso", example = "41800.00")
        BigDecimal egresosMesActual,

        @Schema(description = "Balance neto del mes actual (ingresos - egresos)", example = "20600.00")
        BigDecimal balanceMesActual,

        @Schema(description = "Año de referencia del reporte mensual", example = "2026")
        int anioReferencia,

        @Schema(description = "Mes de referencia del reporte mensual (1-12)", example = "12")
        int mesReferencia,

        @Schema(description = "Flujo de caja de los últimos 6 meses para mini-gráfica de transparencia")
        List<FlujoCajaMesDTO> flujoCajaUltimos6Meses
) {}
