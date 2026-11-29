package com.gotremi.modules.condominio.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MultaCancelacionRequestDTO {

    @NotBlank(message = "El motivo de la cancelación o condonación es obligatorio")
    @Size(min = 5, max = 500, message = "El motivo de cancelación debe tener entre 5 y 500 caracteres")
    private String motivoCancelacion;
}
