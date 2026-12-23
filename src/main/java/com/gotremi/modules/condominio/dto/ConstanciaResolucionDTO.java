package com.gotremi.modules.condominio.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConstanciaResolucionDTO {

    @NotNull(message = "Debe especificar si la solicitud fue aprobada (true) o rechazada (false)")
    private Boolean aprobado;

    @Size(max = 200, message = "El nombre legal del propietario no debe exceder 200 caracteres")
    private String nombrePropietario;

    private UUID firmanteId;

    private LocalDate fechaCorte;

    @Size(max = 500, message = "El motivo de rechazo no debe exceder 500 caracteres")
    private String motivoRechazo;
}
