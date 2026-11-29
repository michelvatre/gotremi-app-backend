package com.gotremi.modules.condominio.dto;

import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PagoDetalleCargoResponseDTO {

    private UUID cargoCasaId;
    private String concepto;
    private String tipoCargo;
    private BigDecimal montoAplicado;
}
