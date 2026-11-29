package com.gotremi.core.notification.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Sobre unificado de eventos emitidos vía WebSocket para clientes frontend y móviles")
public class WebSocketNotificationEnvelope {

    @Schema(description = "Tipo de evento de la notificación", example = "NEW_NOTIFICATION")
    private WebSocketEventType eventType;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSXXX")
    @Schema(description = "Timestamp del evento")
    private OffsetDateTime timestamp;

    @Schema(description = "Identificador del tenant (client_id)", example = "app_mTa42IY_Uucj0Pj8tm-H0g")
    private String tenantId;

    @Schema(description = "Contador de notificaciones no leídas para el usuario receptor", example = "3")
    private Long unreadCount;

    @Schema(description = "Detalle de la notificación o payload del evento")
    private NotificationDetailDTO data;

    public static WebSocketNotificationEnvelope of(WebSocketEventType eventType, String tenantId, Long unreadCount, NotificationDetailDTO data) {
        return WebSocketNotificationEnvelope.builder()
                .eventType(eventType)
                .timestamp(OffsetDateTime.now())
                .tenantId(tenantId)
                .unreadCount(unreadCount)
                .data(data)
                .build();
    }
}
