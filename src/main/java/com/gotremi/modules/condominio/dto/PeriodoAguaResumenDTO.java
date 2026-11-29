package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Resumen del período de lecturas de agua para auditoría y aprobación administrativa")
public class PeriodoAguaResumenDTO {

    @Schema(description = "Año del período", example = "2026")
    private Integer periodoAnio;

    @Schema(description = "Mes del período (1-12)", example = "10")
    private Integer periodoMes;

    @Schema(description = "Total de casas activas en el condominio", example = "85")
    private long totalCasasCondominio;

    @Schema(description = "Total de lecturas capturadas en el período", example = "85")
    private long totalLecturasCapturadas;

    @Schema(description = "Lecturas en estado borrador pendientes de aprobación", example = "85")
    private long lecturasEnBorrador;

    @Schema(description = "Lecturas ya aprobadas y facturadas", example = "0")
    private long lecturasAprobadas;

    @Schema(description = "Casas pendientes de capturar lectura", example = "0")
    private long casasPendientesCaptura;

    @Schema(description = "Porcentaje de avance en la captura (0 - 100%)", example = "100.00")
    private BigDecimal porcentajeAvanceCaptura;

    @Schema(description = "Consumo total acumulado por todas las casas en m3", example = "1180.50")
    private BigDecimal consumoTotalCasasM3;

    @Schema(description = "Consumo registrado en el macro-medidor central en m3", example = "1200.00")
    private BigDecimal consumoMacroMedidorM3;

    @Schema(description = "Diferencia de fuga estimada en m3", example = "19.50")
    private BigDecimal diferenciaFugaM3;

    @Schema(description = "Porcentaje de fuga respecto al macro-medidor", example = "1.63")
    private BigDecimal porcentajeFuga;

    @Schema(description = "Monto total estimado a facturar a los residentes", example = "24500.00")
    private BigDecimal montoTotalFacturacionEstimado;

    @Schema(description = "Estatus general del período", example = "COMPLETO_LISTO_PARA_APROBAR")
    private String estatusPeriodo;

    @Schema(description = "Fecha en que se aprobó el período (si ya fue aprobado)")
    private OffsetDateTime fechaAprobacion;

    @Schema(description = "UUID del administrador que aprobó el período")
    private UUID aprobadoPor;
}
