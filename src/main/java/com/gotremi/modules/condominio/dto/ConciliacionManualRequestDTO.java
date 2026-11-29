package com.gotremi.modules.condominio.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConciliacionManualRequestDTO {

    @NotNull(message = "El campo aprobado es obligatorio (true para conciliar, false para rechazar)")
    private Boolean aprobado;

    @Size(max = 500, message = "El motivo de rechazo no debe exceder 500 caracteres")
    private String motivoRechazo;
}
