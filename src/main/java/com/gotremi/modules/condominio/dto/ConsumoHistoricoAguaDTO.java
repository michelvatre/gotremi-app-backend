package com.gotremi.modules.condominio.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConsumoHistoricoAguaDTO {
    private String mesNombre;
    private Integer periodoAnio;
    private Integer periodoMes;
    private BigDecimal consumoM3;
    private int alturaPorcentaje;
}
