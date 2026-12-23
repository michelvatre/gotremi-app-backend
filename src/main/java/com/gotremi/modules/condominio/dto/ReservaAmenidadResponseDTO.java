package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.EstatusReserva;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReservaAmenidadResponseDTO {

    private UUID id;
    private UUID amenidadId;
    private String nombreAmenidad;
    private UUID casaId;
    private String numeroCasa;
    private UUID usuarioSolicitanteId;
    private LocalDate fechaEvento;
    private LocalTime horaInicio;
    private LocalTime horaFin;
    private String motivoEvento;
    private BigDecimal costoReserva;
    private BigDecimal depositoGarantia;
    private BigDecimal montoTotal;
    private UUID cargoCasaId;
    private EstatusReserva estatus;
    private UUID aprobadoPorUsuarioId;
    private OffsetDateTime fechaAprobacion;
    private String motivoRechazoCancelacion;
    private Boolean puedeCancelar;
    private OffsetDateTime createdAt;

    public static ReservaAmenidadResponseDTO fromEntity(com.gotremi.modules.condominio.entity.ReservaAmenidadEntity entity) {
        return fromEntity(entity, null, false);
    }

    /**
     * Construye el DTO calculando el permiso contextual de cancelación (puedeCancelar)
     * para el usuario autenticado (regla Opción A: Admin en cualquier estado vigente;
     * Residente únicamente sobre sus propias solicitudes en PENDIENTE_APROBACION).
     */
    public static ReservaAmenidadResponseDTO fromEntity(
            com.gotremi.modules.condominio.entity.ReservaAmenidadEntity entity,
            UUID usuarioActualId,
            boolean esAdmin) {
        if (entity == null) return null;
        EstatusReserva estatus = entity.getEstatus();
        boolean esCancelableEstado = estatus != null
                && estatus != EstatusReserva.CANCELADA
                && estatus != EstatusReserva.RECHAZADA;
        boolean puedeCancelar = esCancelableEstado && (
                esAdmin || (estatus == EstatusReserva.PENDIENTE_APROBACION
                        && usuarioActualId != null
                        && usuarioActualId.equals(entity.getUsuarioSolicitanteId()))
        );

        return ReservaAmenidadResponseDTO.builder()
                .id(entity.getId())
                .amenidadId(entity.getAmenidad() != null ? entity.getAmenidad().getId() : null)
                .nombreAmenidad(entity.getAmenidad() != null ? entity.getAmenidad().getNombre() : null)
                .casaId(entity.getCasa() != null ? entity.getCasa().getId() : null)
                .numeroCasa(entity.getCasa() != null ? entity.getCasa().getNumeroIdentificador() : null)
                .usuarioSolicitanteId(entity.getUsuarioSolicitanteId())
                .fechaEvento(entity.getFechaEvento())
                .horaInicio(entity.getHoraInicio())
                .horaFin(entity.getHoraFin())
                .motivoEvento(entity.getMotivoEvento())
                .costoReserva(entity.getCostoReserva())
                .depositoGarantia(entity.getDepositoGarantia())
                .montoTotal(entity.getMontoTotal())
                .cargoCasaId(entity.getCargoCasaId())
                .estatus(estatus)
                .aprobadoPorUsuarioId(entity.getAprobadoPorUsuarioId())
                .fechaAprobacion(entity.getFechaAprobacion())
                .motivoRechazoCancelacion(entity.getMotivoRechazoCancelacion())
                .puedeCancelar(puedeCancelar)
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
