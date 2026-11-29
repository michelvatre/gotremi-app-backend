package com.gotremi.modules.condominio.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReservaAmenidadRequestDTO {

    @NotNull(message = "El ID de la amenidad es obligatorio")
    private UUID amenidadId;

    @NotNull(message = "El ID de la casa es obligatorio")
    private UUID casaId;

    @NotNull(message = "La fecha del evento es obligatoria")
    private LocalDate fechaEvento;

    @NotNull(message = "La hora de inicio es obligatoria")
    private LocalTime horaInicio;

    @NotNull(message = "La hora de fin es obligatoria")
    private LocalTime horaFin;

    @Size(max = 255, message = "El motivo no debe exceder 255 caracteres")
    private String motivoEvento;
}
