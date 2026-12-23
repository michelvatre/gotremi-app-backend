package com.gotremi.modules.condominio.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MultaResponseDTO {

    private UUID id;
    private UUID casaId;
    private String numeroCasa;
    private UUID conceptoId;
    private String conceptoClave;
    private String conceptoNombre;
    private String categoriaMulta;
    private String motivo;
    private BigDecimal monto;
    private OffsetDateTime fechaIncidencia;
    private String evidenciaImagenUrl;
    private String evidenciaDocumentoUrl;
    private UUID cargoCasaId;
    private String estatus;
    private String motivoCancelacion;
    private OffsetDateTime fechaCancelacion;
    private UUID canceladoPorUsuarioId;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
