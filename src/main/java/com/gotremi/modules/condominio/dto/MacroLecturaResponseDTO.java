package com.gotremi.modules.condominio.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MacroLecturaResponseDTO {

    private UUID id;
    private Integer periodoAnio;
    private Integer periodoMes;
    private LocalDate fechaLectura;
    private BigDecimal lecturaAnteriorM3;
    private BigDecimal lecturaActualM3;
    private BigDecimal consumoTotalM3;
    private BigDecimal montoReciboOficial;
    private BigDecimal costoPromedioM3;
    private String fotoMacroMedidorUrl;
    private String fotoReciboOficialUrl;
    private BigDecimal sumaConsumoCasasM3;
    private BigDecimal diferenciaM3Fuga;
    private OffsetDateTime createdAt;
}
