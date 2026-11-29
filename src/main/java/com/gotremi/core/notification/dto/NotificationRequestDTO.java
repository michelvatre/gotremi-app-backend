package com.gotremi.core.notification.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Solicitud para emisión de notificación")
public class NotificationRequestDTO {

    @Schema(description = "Identificador del usuario destino (UUID). Obligatorio si esBroadcast es false y rolDestino es null", example = "b9fcf72b-3b04-4c51-8ee5-fb8fd66d128b")
    private String usuarioDestinoId;

    @Schema(description = "Rol de destino opcional si la notificación está dirigida a un rol específico del tenant (ej: ADMIN)", example = "ADMIN")
    private String rolDestino;

    @Schema(description = "Correo electrónico del destinatario para canal EMAIL", example = "usuario@empresa.com")
    private String emailDestino;

    @NotBlank(message = "El tipo de notificación es obligatorio")
    @Size(max = 50, message = "El tipo de notificación no debe exceder 50 caracteres")
    @Schema(description = "Tipo o severidad visual de la notificación según catálogo (SUCCESS, ERROR, WARNING, INFO, SECURITY, PAYMENT, SOLICITUD, GENERAL)", example = "SUCCESS", allowableValues = {"SUCCESS", "ERROR", "WARNING", "INFO", "SECURITY", "PAYMENT", "SOLICITUD", "GENERAL"}, defaultValue = "INFO")
    @Builder.Default
    private String tipo = "INFO";

    @NotBlank(message = "El canal de notificación es obligatorio")
    @Pattern(regexp = "^(WEBSOCKET|EMAIL|TODOS)$", message = "El canal debe ser WEBSOCKET, EMAIL o TODOS")
    @Schema(description = "Canal de distribución", example = "WEBSOCKET", allowableValues = {"WEBSOCKET", "EMAIL", "TODOS"}, defaultValue = "WEBSOCKET")
    @Builder.Default
    private String canal = "WEBSOCKET";

    @NotBlank(message = "El título de la notificación es obligatorio")
    @Size(max = 255, message = "El título no debe exceder 255 caracteres")
    @Schema(description = "Título o asunto de la notificación", example = "Aviso de actualización de catálogo")
    private String titulo;

    @NotBlank(message = "El contenido de la notificación es obligatorio")
    @Schema(description = "Cuerpo completo del mensaje", example = "Se han actualizado los precios de panadería para el mes entrante.")
    private String contenido;

    @Schema(description = "Metadatos complementarios estructurados", example = "{\"modulo\": \"PRODUCTOS\", \"ruta\": \"/catalogo/panes\"}")
    private Map<String, Object> metadatos;

    @Schema(description = "Indica si la notificación se emitirá como broadcast masivo a todos los usuarios del tenant", example = "false", defaultValue = "false")
    @Builder.Default
    private Boolean esBroadcast = false;
}
