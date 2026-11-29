package com.gotremi.core.notification.dispatcher;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gotremi.core.notification.dto.NotificationDetailDTO;
import com.gotremi.core.notification.dto.WebSocketEventType;
import com.gotremi.core.notification.dto.WebSocketNotificationEnvelope;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketNotificationDispatcher {

    private final SimpMessagingTemplate messagingTemplate;
    private final ObjectMapper objectMapper;

    public void dispatchBroadcast(String tenantId, NotificationDetailDTO notification) {
        log.debug("[WebSocket Dispatcher] Paso 1/2 - Construyendo payload broadcast para tenant: {}", tenantId);
        
        WebSocketNotificationEnvelope envelope = WebSocketNotificationEnvelope.of(
                WebSocketEventType.NEW_NOTIFICATION,
                tenantId,
                null,
                notification
        );

        String destination = String.format("/topic/tenants.%s.broadcast", tenantId);
        logOutboundMessage("BROADCAST", destination, null, tenantId, envelope);
        messagingTemplate.convertAndSend(destination, envelope);
    }

    public void dispatchAdminTopic(String tenantId, NotificationDetailDTO notification) {
        log.debug("[WebSocket Dispatcher] Paso 1/2 - Construyendo payload administrativo para tenant: {}", tenantId);
        
        WebSocketNotificationEnvelope envelope = WebSocketNotificationEnvelope.of(
                WebSocketEventType.NEW_NOTIFICATION,
                tenantId,
                null,
                notification
        );

        String destination = String.format("/topic/tenants.%s.admin", tenantId);
        logOutboundMessage("ADMIN_TOPIC", destination, null, tenantId, envelope);
        messagingTemplate.convertAndSend(destination, envelope);
    }

    public void dispatchDirect(String userId, String tenantId, NotificationDetailDTO notification, long unreadCount) {
        log.debug("[WebSocket Dispatcher] Paso 1/2 - Construyendo sobre unicast para usuario: {}, tenant: {}", userId, tenantId);
        
        WebSocketNotificationEnvelope envelope = WebSocketNotificationEnvelope.of(
                WebSocketEventType.NEW_NOTIFICATION,
                tenantId,
                unreadCount,
                notification
        );

        String destination = String.format("/user/%s/queue/notifications", userId);
        logOutboundMessage("DIRECT_USER", destination, userId, tenantId, envelope);
        messagingTemplate.convertAndSendToUser(userId, "/queue/notifications", envelope);
    }

    public void dispatchBadgeUpdate(String userId, String tenantId, long unreadCount, WebSocketEventType eventType, NotificationDetailDTO data) {
        log.debug("[WebSocket Dispatcher] Paso 1/2 - Notificando actualización de badge. userId={}, unreadCount={}, eventType={}",
                userId, unreadCount, eventType);

        WebSocketNotificationEnvelope envelope = WebSocketNotificationEnvelope.of(
                eventType,
                tenantId,
                unreadCount,
                data
        );

        String destination = String.format("/user/%s/queue/badge-count", userId);
        logOutboundMessage("BADGE_UPDATE", destination, userId, tenantId, envelope);
        messagingTemplate.convertAndSendToUser(userId, "/queue/badge-count", envelope);
    }

    private void logOutboundMessage(String tipo, String destination, String userId, String tenantId, WebSocketNotificationEnvelope envelope) {
        String jsonPayload;
        try {
            jsonPayload = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(envelope);
        } catch (JsonProcessingException e) {
            jsonPayload = String.valueOf(envelope);
        }

        log.info("""
                
                ========================= [WEBSOCKET OUTBOUND MESSAGE] =========================
                Tipo Envío   : {}
                Destino      : {}
                Tenant       : {}
                Usuario Dest : {}
                Payload JSON :
                {}
                ================================================================================
                """, tipo, destination, tenantId, userId != null ? userId : "N/A (Broadcast/Admin)", jsonPayload);
    }
}
