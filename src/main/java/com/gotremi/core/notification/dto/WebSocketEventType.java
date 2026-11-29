package com.gotremi.core.notification.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Tipo de evento de notificación emitido por WebSocket")
public enum WebSocketEventType {
    NEW_NOTIFICATION,
    NOTIFICATION_READ,
    ALL_NOTIFICATIONS_READ,
    NOTIFICATION_DISMISSED,
    BADGE_COUNT_UPDATED
}
