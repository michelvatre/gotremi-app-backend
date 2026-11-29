package com.gotremi.core.storage.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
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
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Metadatos y detalles de acceso del archivo almacenado")
public class FileResponseDTO {

    @Schema(description = "Identificador único UUID del archivo", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
    private UUID id;

    @Schema(description = "Identificador del Tenant propietario", example = "tenant-default")
    private String tenantId;

    @Schema(description = "Módulo o categoría del archivo", example = "IMAGEN")
    private String modulo;

    @Schema(description = "Nombre original del archivo cargado", example = "foto_perfil.jpg")
    private String nombreOriginal;

    @Schema(description = "Ruta o clave única en Cloudflare R2", example = "tenants/tenant-default/IMAGEN/3fa85f64-5717-4562-b3fc-2c963f66afa6.jpg")
    private String storageKey;

    @Schema(description = "Nombre del bucket en R2", example = "gotremi-storage")
    private String bucketName;

    @Schema(description = "Tipo MIME validado por Magic Bytes", example = "image/jpeg")
    private String mimeType;

    @Schema(description = "Extensión del archivo", example = "jpg")
    private String extension;

    @Schema(description = "Tamaño en bytes", example = "245760")
    private Long tamanioBytes;

    @Schema(description = "Checksum SHA-256 de integridad", example = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
    private String checksumSha256;

    @Schema(description = "Indica si el archivo es público", example = "true")
    private Boolean esPublico;

    @Schema(description = "URL pública de acceso directo (si aplica)", example = "https://pub-xxxx.r2.dev/tenants/tenant-default/IMAGEN/3fa85f64.jpg")
    private String urlPublica;

    @Schema(description = "UUID o identificador del usuario que cargó el archivo", example = "usr-1234-uuid")
    private String creadoPor;

    @Schema(description = "UUID o identificador del último usuario que actualizó el archivo", example = "usr-1234-uuid")
    private String actualizadoPor;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSXXX")
    @Schema(description = "Fecha y hora de creación", example = "2026-09-17T20:45:00.123-06:00")
    private OffsetDateTime createdAt;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSXXX")
    @Schema(description = "Fecha y hora de última actualización", example = "2026-09-17T20:45:00.123-06:00")
    private OffsetDateTime updatedAt;
}
