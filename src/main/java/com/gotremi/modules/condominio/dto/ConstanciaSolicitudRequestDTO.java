package com.gotremi.modules.condominio.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConstanciaSolicitudRequestDTO {

    @NotNull(message = "El identificador de la vivienda (casaId) es obligatorio")
    private UUID casaId;

    @Size(max = 200, message = "El nombre sugerido del propietario no debe exceder 200 caracteres")
    private String nombrePropietarioSugerido;

    @Size(max = 300, message = "El motivo de la solicitud no debe exceder 300 caracteres")
    private String motivoSolicitud;
}
