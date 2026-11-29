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
public class DocumentoCondominioDTO {

    private UUID id;

    @NotBlank(message = "El título del documento es obligatorio (ej. Reglamento Interno, Acta de Asamblea 2026)")
    @Size(max = 150, message = "El título no debe exceder 150 caracteres")
    private String titulo;

    @NotBlank(message = "La categoría del documento es obligatoria (ej. REGLAMENTOS, ASAMBLEAS, COMUNICADOS, FINANZAS)")
    @Size(max = 50, message = "La categoría no debe exceder 50 caracteres")
    private String categoria;

    private String descripcion;

    @NotBlank(message = "La URL del archivo en Cloudflare R2 / S3 es obligatoria")
    private String archivoUrl;

    @Builder.Default
    private Boolean esPublicoResidentes = true;

    private OffsetDateTime createdAt;
}
