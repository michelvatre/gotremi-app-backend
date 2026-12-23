package com.gotremi.core.storage.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Respuesta con URL prefirmada PUT para carga directa desde el navegador a Cloudflare R2")
public class PresignedUploadResponseDTO {

    @Schema(description = "Identificador UUID del archivo registrado en estado PENDING", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
    private UUID fileId;

    @Schema(description = "URL prefirmada PUT temporal de Cloudflare R2")
    private String uploadUrl;

    @Schema(description = "Ruta o clave segura asignada en R2", example = "public/tenants/tenant-default/EVIDENCIAS_CARGO/3fa85f64.mp4")
    private String storageKey;

    @Schema(description = "Segundos de vigencia de la URL prefirmada", example = "900")
    private long expiresInSeconds;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSXXX")
    @Schema(description = "Fecha y hora exacta de expiración de la sesión de carga")
    private OffsetDateTime expiresAt;

    @Schema(description = "Cabeceras requeridas que el cliente debe incluir exactamente en el PUT hacia R2")
    private Map<String, String> requiredHeaders;
}
