package com.gotremi.modules.condominio.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Códigos de eventos de dominio emitidos en los metadatos de las notificaciones en tiempo real")
public enum CodigoEventoNotificacion {
    SOLICITUD_ACCESO_NUEVA,
    SOLICITUD_ACCESO_APROBADA,
    SOLICITUD_ACCESO_RECHAZADA,
    SOLICITUD_ACCESO_CANCELADA,
    ACCESO_REVOCADO,
    CARGO_EMITIDO,
    CARGO_CANCELADO
}
