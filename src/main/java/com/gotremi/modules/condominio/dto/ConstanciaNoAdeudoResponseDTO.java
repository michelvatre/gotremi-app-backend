package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.EstatusConstanciaNoAdeudo;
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
public class ConstanciaNoAdeudoResponseDTO {

    private UUID id;
    private UUID casaId;
    private String numeroCasa;
    private UUID usuarioSolicitanteId;
    private String folio;
    private String nombrePropietario;
    private String motivoSolicitud;
    private EstatusConstanciaNoAdeudo estatus;
    private UUID firmanteId;
    private String firmanteNombre;
    private String firmanteCargo;
    private LocalDate fechaEmision;
    private LocalDate fechaCorte;
    private BigDecimal costoExpedicion;
    private UUID cargoCasaId;
    private UUID aprobadoPorUsuarioId;
    private OffsetDateTime fechaAprobacion;
    private String motivoRechazoCancelacion;
    private Boolean vigente;
    private Boolean expiradaPorFecha;
    private BigDecimal adeudoActualCasa;
    private Boolean puedeDescargar;
    private String codigoEstadoDescarga;
    private String motivoBloqueoDescarga;
    private Boolean puedeCancelar;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
