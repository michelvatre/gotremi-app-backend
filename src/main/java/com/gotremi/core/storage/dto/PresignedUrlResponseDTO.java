package com.gotremi.core.storage.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Detalle de URL prefirmada temporal para descarga segura")
public class PresignedUrlResponseDTO {

    @Schema(description = "Identificador del archivo", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
    private UUID archivoId;

    @Schema(description = "URL prefirmada temporal para descarga directa", example = "https://gotremi.r2.cloudflarestorage.com/gotremi-storage/tenants/...")
    private String presignedUrl;

    @Schema(description = "Tiempo de validez en minutos", example = "60")
    private int expiraEnMinutos;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSXXX")
    @Schema(description = "Fecha y hora exacta de expiración", example = "2026-09-17T21:45:00.123-06:00")
    private OffsetDateTime expiraAt;
}
