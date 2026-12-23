package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

@Schema(description = "Evento del calendario comunitario de amenidades (sin datos personales de vecinos)")
public record EventoCalendarioAmenidadDTO(
        UUID reservaId,
        UUID amenidadId,
        String nombreAmenidad,
        LocalDate fechaEvento,
        LocalTime horaInicio,
        LocalTime horaFin,
        String estatus,
        boolean esMiCasa
) {}
