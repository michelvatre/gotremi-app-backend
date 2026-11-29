package com.gotremi.core.response;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ResponseFormatTest {

    @Test
    @DisplayName("Debe construir una ApiResponse de éxito con la estructura homologada")
    void shouldBuildSuccessApiResponse() {
        Map<String, String> payload = Map.of("nombre", "Pan Integral", "precio", "25.50");
        ApiResponse<Map<String, String>> response = ApiResponse.success(payload, "OP-PAN-001", "Producto creado exitosamente.");

        assertNotNull(response);
        assertNotNull(response.getData());
        assertEquals("Pan Integral", response.getData().get("nombre"));

        NotificacionDTO notificacion = response.getNotificacion();
        assertNotNull(notificacion);
        assertNotNull(notificacion.getTimestamp());
        assertEquals("200", notificacion.getHttpCode());
        assertEquals("success", notificacion.getHttpMsg());
        assertEquals("OP-PAN-001", notificacion.getCodError());
        assertEquals("Producto creado exitosamente.", notificacion.getMsgError());
    }

    @Test
    @DisplayName("Debe construir un ErrorNotificationResponse con la estructura de error homologada")
    void shouldBuildErrorNotificationResponse() {
        ErrorNotificationResponse errorResponse = ErrorNotificationResponse.of(
                HttpStatus.BAD_REQUEST,
                "OP-AP-003",
                "El alias ya se encuentra registrado."
        );

        assertNotNull(errorResponse);
        NotificacionDTO notificacion = errorResponse.getNotificacion();
        assertNotNull(notificacion);
        assertNotNull(notificacion.getTimestamp());
        assertEquals("400", notificacion.getHttpCode());
        assertEquals("Bad Request", notificacion.getHttpMsg());
        assertEquals("OP-AP-003", notificacion.getCodError());
        assertEquals("El alias ya se encuentra registrado.", notificacion.getMsgError());
    }
}
