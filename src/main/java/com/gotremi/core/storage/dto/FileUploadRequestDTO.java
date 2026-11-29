package com.gotremi.core.storage.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Parámetros opcionales para la carga de archivos")
public class FileUploadRequestDTO {

    @JsonAlias({"categoria", "modulo", "category"})
    @Schema(description = "Módulo o categoría funcional del archivo", example = "IMAGEN", defaultValue = "GENERAL")
    private String modulo;

    @JsonAlias({"publico", "isPublic", "esPublico"})
    @Schema(description = "Indica si el archivo tendrá visibilidad y acceso público directo", example = "true", defaultValue = "false")
    private Boolean esPublico;
}
