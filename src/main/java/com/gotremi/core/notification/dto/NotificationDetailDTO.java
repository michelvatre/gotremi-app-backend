package com.gotremi.core.notification.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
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
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Detalle completo de una notificación")
public class NotificationDetailDTO {

    @Schema(description = "Identificador único de la notificación", example = "d290f1ee-6c54-4b01-90e6-d701748f0851")
    private UUID id;

    @Schema(description = "Identificador del tenant propietario", example = "app_mTa42IY_Uucj0Pj8tm-H0g")
    private String tenantId;

    @Schema(description = "Identificador del usuario receptor si fue directa", example = "b9fcf72b-3b04-4c51-8ee5-fb8fd66d128b")
    private String usuarioDestinoId;

    @Schema(description = "Rol de destino si la notificación es para un grupo de rol", example = "ADMIN")
    private String rolDestino;

    @Schema(description = "Correo electrónico destino", example = "usuario@empresa.com")
    private String emailDestino;

    @Schema(description = "Tipo funcional de la notificación", example = "CAMBIO_PRECIO")
    private String tipo;

    @Schema(description = "Canal de distribución", example = "WEBSOCKET")
    private String canal;

    @Schema(description = "Título de la notificación", example = "Aviso de actualización")
    private String titulo;

    @Schema(description = "Cuerpo del mensaje", example = "Se han actualizado los precios...")
    private String contenido;

    @Schema(description = "Metadatos adicionales en formato clave-valor")
    private Map<String, Object> metadatos;

    @Schema(description = "Indica si la notificación es broadcast para todo el tenant", example = "true")
    private Boolean esBroadcast;

    @Schema(description = "Nombre o identificador del emisor de la notificación", example = "michelvatre")
    private String enviadoPor;

    @Schema(description = "Indica si el usuario actual ya marcó como leída esta notificación", example = "false")
    private Boolean leida;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSXXX")
    @Schema(description = "Fecha y hora en que el usuario leyó la notificación")
    private OffsetDateTime leidaEn;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSXXX")
    @Schema(description = "Fecha y hora de emisión de la notificación")
    private OffsetDateTime createdAt;
}
