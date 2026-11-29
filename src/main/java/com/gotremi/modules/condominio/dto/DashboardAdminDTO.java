package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

@Schema(description = "DTO ejecutivo global para el Dashboard administrativo del condominio")
public record DashboardAdminDTO(
        @Schema(description = "Año del reporte analítico", example = "2026")
        int anio,

        @Schema(description = "Mes del reporte analítico (1-12)", example = "9")
        int mes,

        @Schema(description = "Total de casas activas en el condominio", example = "84")
        long totalCasasActivas,

        @Schema(description = "Total de casas al corriente", example = "72")
        long totalCasasAlCorriente,

        @Schema(description = "Total de casas con mora o adeudos vencidos", example = "12")
        long totalCasasMorosas,

        @Schema(description = "Porcentaje de morosidad global", example = "14.28")
        BigDecimal porcentajeMorosidad,

        @Schema(description = "Monto total de la cartera vencida acumulada", example = "48600.00")
        BigDecimal carteraVencidaTotal,

        @Schema(description = "Monto total de cobranza e ingresos recaudados en el mes", example = "125000.00")
        BigDecimal ingresosMesActual,

        @Schema(description = "Monto total de egresos y compras del mes", example = "98500.00")
        BigDecimal egresosMesActual,

        @Schema(description = "Balance neto mensual en caja (Ingresos - Egresos)", example = "26500.00")
        BigDecimal balanceMesActual,

        @Schema(description = "Serie de tiempo mensual de ingresos vs egresos (12 meses) para gráficos")
        List<FlujoCajaMesDTO> flujoCajaAnual,

        @Schema(description = "Ranking de unidades con mayor saldo vencido")
        List<TopDeudorDTO> topDeudores,

        @Schema(description = "Bandeja de pendientes operacionales y de gobernanza")
        PendientesAtencionDTO pendientes,

        @Schema(description = "Total de metros cúbicos consumidos por micro-medidores en el mes", example = "1420.50")
        BigDecimal consumoTotalAguaMesM3,

        @Schema(description = "Metros cúbicos medidos por el macro-medidor general en el mes", example = "1510.00")
        BigDecimal macroMedidorAguaMesM3,

        @Schema(description = "Diferencia o volumen de fuga en red hidráulica en m3", example = "89.50")
        BigDecimal diferenciaAguaM3
) {}
