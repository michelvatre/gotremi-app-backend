package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.EstatusSolicitudDispositivo;
import com.gotremi.modules.condominio.enums.TipoDispositivoAcceso;
import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SolicitudDispositivoResponseDTO {

    private UUID id;
    private UUID casaId;
    private String numeroCasa;
    private UUID usuarioSolicitanteId;
    private TipoDispositivoAcceso tipoDispositivo;
    private UUID conceptoId;
    private Integer cantidad;
    private BigDecimal costoUnitario;
    private BigDecimal montoTotal;
    private String motivo;
    private EstatusSolicitudDispositivo estatus;
    private UUID cargoCasaId;
    private UUID aprobadoPorUsuarioId;
    private OffsetDateTime fechaAprobacion;
    private OffsetDateTime fechaEntrega;
    private OffsetDateTime createdAt;
}
