package com.gotremi.modules.condominio.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConstanciaFirmanteDTO {

    private UUID id;

    @NotBlank(message = "El nombre completo del firmante es obligatorio")
    @Size(max = 150)
    private String nombreCompleto;

    @NotBlank(message = "El cargo o puesto del firmante es obligatorio (ej. Presidente de la Mesa Directiva)")
    @Size(max = 150)
    private String cargo;

    @Size(max = 2000)
    private String firmaImagenUrl;

    @Builder.Default
    private Boolean esPredeterminado = false;

    @Builder.Default
    private Boolean activo = true;

    private OffsetDateTime createdAt;

    private OffsetDateTime updatedAt;
}
