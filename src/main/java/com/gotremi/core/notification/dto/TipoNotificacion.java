package com.gotremi.core.notification.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Catálogo unificado de tipos y severidad de notificaciones para iconografía, colores y categorización visual en el frontend")
public enum TipoNotificacion {

    @Schema(description = "Operación exitosa o aprobada (Icono: Check Circle | Color: Verde Esmeralda)")
    SUCCESS,

    @Schema(description = "Operación fallida, rechazada o error (Icono: X Circle | Color: Rojo / Coral)")
    ERROR,

    @Schema(description = "Alerta preventiva o advertencia (Icono: Alert Triangle | Color: Ámbar / Dorado)")
    WARNING,

    @Schema(description = "Información general o circular (Icono: Info Circle | Color: Azul Cielo)")
    INFO,

    @Schema(description = "Evento de seguridad de cuenta o tokens (Icono: Shield Alert | Color: Púrpura / Carmesí)")
    SECURITY,

    @Schema(description = "Operación financiera, pago o facturación (Icono: Dollar / Card | Color: Verde Finanzas)")
    PAYMENT,

    @Schema(description = "Trámite, vinculación o solicitud pendiente (Icono: User Plus / Clipboard | Color: Índigo / Real Blue)")
    SOLICITUD,

    @Schema(description = "Mensaje general o broadcast (Icono: Bell | Color: Teal Corporativo)")
    GENERAL;

    public static TipoNotificacion fromString(String value) {
        if (value == null || value.isBlank()) {
            return INFO;
        }
        String upper = value.trim().toUpperCase();
        return switch (upper) {
            case "SUCCESS", "APROBADA", "APROBADO", "OK" -> SUCCESS;
            case "ERROR", "RECHAZADA", "RECHAZADO", "DANGER", "FALLO" -> ERROR;
            case "WARNING", "ALERTA", "ADVERTENCIA", "WARN" -> WARNING;
            case "INFO", "INFORMATIVA", "INFORMATIVO", "SISTEMA" -> INFO;
            case "SECURITY", "SEGURIDAD" -> SECURITY;
            case "PAYMENT", "FACTURACION", "FINANZAS", "PAGO", "COBRO" -> PAYMENT;
            case "SOLICITUD", "PENDIENTE", "SOLICITUD_ACCESO", "VINCULACION" -> SOLICITUD;
            case "GENERAL", "BROADCAST", "ANUNCIO" -> GENERAL;
            default -> {
                try {
                    yield TipoNotificacion.valueOf(upper);
                } catch (IllegalArgumentException e) {
                    yield INFO;
                }
            }
        };
    }
}
