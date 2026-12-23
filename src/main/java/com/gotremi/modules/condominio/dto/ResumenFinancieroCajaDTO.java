package com.gotremi.modules.condominio.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResumenFinancieroCajaDTO {

    private BigDecimal totalIngresos;
    private BigDecimal totalEgresos;
    private BigDecimal balanceDisponible;
    private BigDecimal saldoBanco;
    private BigDecimal saldoCajaChica;
    private long totalMovimientos;
    private LocalDate fechaInicio;
    private LocalDate fechaFin;
    private OffsetDateTime fechaCorte;
}
