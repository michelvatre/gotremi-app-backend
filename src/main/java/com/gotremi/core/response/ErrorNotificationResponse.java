package com.gotremi.core.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Envoltorio unificado homologado para respuestas de error")
public class ErrorNotificationResponse {

    @Schema(description = "Detalle de la notificación de error")
    private NotificacionDTO notificacion;

    public static ErrorNotificationResponse of(HttpStatus status, String codError, String msgError) {
        return ErrorNotificationResponse.builder()
                .notificacion(NotificacionDTO.error(status, codError, msgError))
                .build();
    }
}
