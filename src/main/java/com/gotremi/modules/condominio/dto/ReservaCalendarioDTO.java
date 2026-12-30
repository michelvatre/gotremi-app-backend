package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.EstatusReserva;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Vista pública/residente de ocupación en el calendario de amenidades.
 * No expone datos personales, identificador de casa, motivo del evento ni montos.
 */
public record ReservaCalendarioDTO(
        UUID id,
        UUID amenidadId,
        String nombreAmenidad,
        LocalDate fechaEvento,
        LocalTime horaInicio,
        LocalTime horaFin,
        EstatusReserva estatus
) {
    public static ReservaCalendarioDTO fromResponse(ReservaAmenidadResponseDTO dto) {
        if (dto == null) {
            return null;
        }
        return new ReservaCalendarioDTO(
                dto.getId(),
                dto.getAmenidadId(),
                dto.getNombreAmenidad(),
                dto.getFechaEvento(),
                dto.getHoraInicio(),
                dto.getHoraFin(),
                dto.getEstatus()
        );
    }
}
