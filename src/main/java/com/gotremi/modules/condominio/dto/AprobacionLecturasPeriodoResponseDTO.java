package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Respuesta tras la aprobación y emisión masiva de cargos de agua del período")
public class AprobacionLecturasPeriodoResponseDTO {

    @Schema(description = "Año del período procesado", example = "2026")
    private Integer periodoAnio;

    @Schema(description = "Mes del período procesado", example = "10")
    private Integer periodoMes;

    @Schema(description = "Total de lecturas aprobadas y facturadas", example = "85")
    private int totalLecturasAprobadas;

    @Schema(description = "Total de cargos de cobranza generados", example = "85")
    private int totalCargosGenerados;

    @Schema(description = "Monto monetario global facturado", example = "24500.00")
    private BigDecimal montoTotalFacturado;

    @Schema(description = "Total de m3 facturados en el período", example = "1180.50")
    private BigDecimal totalM3Facturados;

    @Schema(description = "Indica si el período se aprobó en modo histórico sin emitir cargos", example = "false")
    private Boolean soloRegistroHistorico;

    @Schema(description = "Fecha y hora de la aprobación")
    private OffsetDateTime fechaAprobacion;
}
