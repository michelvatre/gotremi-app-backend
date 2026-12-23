package com.gotremi.core.storage.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Metadatos iniciales para solicitar una URL prefirmada PUT de carga directa a Cloudflare R2")
public class PresignedUploadRequestDTO {

    @NotBlank(message = "El nombre original del archivo es obligatorio.")
    @Size(max = 255, message = "El nombre original no debe exceder 255 caracteres.")
    @Schema(description = "Nombre original del archivo", example = "evidencia-porton.mp4")
    private String nombreOriginal;

    @NotBlank(message = "El tipo MIME es obligatorio.")
    @Size(max = 100, message = "El tipo MIME no debe exceder 100 caracteres.")
    @Schema(description = "Tipo MIME declarado del archivo", example = "video/mp4")
    private String mimeType;

    @NotNull(message = "El tamaño en bytes es obligatorio.")
    @Min(value = 1, message = "El tamaño del archivo debe ser mayor a cero bytes.")
    @Schema(description = "Tamaño exacto del archivo en bytes", example = "84500120")
    private Long tamanioBytes;

    @Size(max = 50, message = "El módulo no debe exceder 50 caracteres.")
    @Schema(description = "Categoría o módulo funcional configurado", example = "EVIDENCIAS_CARGO")
    private String modulo;

    @Schema(description = "Define si el archivo será público (ignorado si la categoría fuerza privacidad)", example = "true")
    private Boolean esPublico;
}
