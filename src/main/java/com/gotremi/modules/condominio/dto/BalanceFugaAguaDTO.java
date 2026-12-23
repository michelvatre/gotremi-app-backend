package com.gotremi.modules.condominio.dto;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BalanceFugaAguaDTO {

    private Integer periodoAnio;
    private Integer periodoMes;
    private BigDecimal consumoMacroM3;
    private BigDecimal montoReciboOficial;
    private BigDecimal sumaConsumoCasasM3;
    private BigDecimal diferenciaFugaM3;
    private BigDecimal porcentajeFuga;
    private BigDecimal costoEstimadoFuga;
    private BigDecimal montoTotalFacturacionEstimado;
    private BigDecimal diferenciaRecaudacionVsRecibo;
    private BigDecimal precioSugeridoEquilibrioM3;
}
