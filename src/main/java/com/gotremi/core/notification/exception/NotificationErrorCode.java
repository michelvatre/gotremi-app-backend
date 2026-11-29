package com.gotremi.core.notification.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum NotificationErrorCode {

    // Éxitos operacionales
    SUCCESS_UNREAD_COUNT("NOT-OPER-000", HttpStatus.OK, "Conteo de no leídas consultado exitosamente."),
    SUCCESS_SEND_DIRECT("NOT-OPER-001", HttpStatus.CREATED, "Notificación directa enviada exitosamente."),
    SUCCESS_SEND_BROADCAST("NOT-OPER-002", HttpStatus.CREATED, "Notificación masiva (broadcast) enviada exitosamente."),
    SUCCESS_MARK_READ("NOT-OPER-003", HttpStatus.OK, "Notificación marcada como leída exitosamente."),
    SUCCESS_MARK_ALL_READ("NOT-OPER-004", HttpStatus.OK, "Todas las notificaciones fueron marcadas como leídas."),
    SUCCESS_INBOX_QUERY("NOT-OPER-005", HttpStatus.OK, "Buzón de notificaciones consultado exitosamente."),
    SUCCESS_DISMISS("NOT-OPER-006", HttpStatus.OK, "Notificación descartada del buzón exitosamente."),

    // Validaciones
    ERR_TITLE_EMPTY("NOT-VAL-001", HttpStatus.BAD_REQUEST, "El título de la notificación es obligatorio."),
    ERR_CONTENT_EMPTY("NOT-VAL-002", HttpStatus.BAD_REQUEST, "El contenido de la notificación es obligatorio."),
    ERR_RECIPIENT_REQUIRED("NOT-VAL-003", HttpStatus.BAD_REQUEST, "Debe especificar un usuario destinatario cuando la notificación no es de tipo broadcast."),
    ERR_INVALID_CHANNEL("NOT-VAL-004", HttpStatus.BAD_REQUEST, "El canal de notificación especificado no es válido."),
    ERR_INVALID_EMAIL("NOT-VAL-005", HttpStatus.BAD_REQUEST, "La dirección de correo electrónico proporcionada no tiene un formato válido."),

    // Recursos no encontrados
    ERR_NOTIFICATION_NOT_FOUND("NOT-NOTF-001", HttpStatus.NOT_FOUND, "La notificación solicitada no existe o fue eliminada."),


    // Seguridad y Tenant
    ERR_TENANT_ACCESS_DENIED("NOT-SEC-001", HttpStatus.FORBIDDEN, "No tiene permisos para interactuar con notificaciones de este tenant."),
    ERR_WEBSOCKET_UNAUTHORIZED("NOT-SEC-002", HttpStatus.UNAUTHORIZED, "Fallo de autenticación en conexión WebSocket: Token JWT inválido o ausente."),
    ERR_WEBSOCKET_FORBIDDEN_TOPIC("NOT-SEC-003", HttpStatus.FORBIDDEN, "Intento de suscripción no autorizado: El tópico no pertenece a su tenant."),

    // Infraestructura / Servidor
    ERR_EMAIL_DISPATCH_FAILED("NOT-EXT-001", HttpStatus.BAD_GATEWAY, "Ocurrió un error al despachar el correo electrónico vía SMTP."),
    ERR_INTERNAL_SERVER_ERROR("NOT-SRV-500", HttpStatus.INTERNAL_SERVER_ERROR, "Ha ocurrido un error interno inesperado en el módulo de notificaciones.");

    private final String codError;
    private final HttpStatus httpStatus;
    private final String defaultMessage;
}
