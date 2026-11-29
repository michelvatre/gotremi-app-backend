package com.gotremi.core.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Detalle de notificación homologada de la respuesta corporativa")
public class NotificacionDTO {

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSXXX")
    @Schema(description = "Timestamp de la operación con zona horaria", example = "2026-09-16T16:40:00.123-06:00")
    private OffsetDateTime timestamp;

    @Schema(description = "Código de estado HTTP", example = "200")
    private String httpCode;

    @Schema(description = "Mensaje descriptivo del estado HTTP", example = "success")
    private String httpMsg;

    @Schema(description = "Código de negocio o error corporativo", example = "OP-AP-001")
    private String codError;

    @Schema(description = "Mensaje detallado del resultado de la operación", example = "Operación realizada exitosamente.")
    private String msgError;

    public static NotificacionDTO success(String codError, String msgError) {
        return NotificacionDTO.builder()
                .timestamp(OffsetDateTime.now())
                .httpCode(String.valueOf(HttpStatus.OK.value()))
                .httpMsg("success")
                .codError(codError != null ? codError : "OP-000")
                .msgError(msgError != null ? msgError : "Operación realizada exitosamente.")
                .build();
    }

    public static NotificacionDTO created(String codError, String msgError) {
        return NotificacionDTO.builder()
                .timestamp(OffsetDateTime.now())
                .httpCode(String.valueOf(HttpStatus.CREATED.value()))
                .httpMsg("Created")
                .codError(codError != null ? codError : "OP-000")
                .msgError(msgError != null ? msgError : "Recurso creado exitosamente.")
                .build();
    }

    public static NotificacionDTO error(HttpStatus status, String codError, String msgError) {
        return NotificacionDTO.builder()
                .timestamp(OffsetDateTime.now())
                .httpCode(String.valueOf(status.value()))
                .httpMsg(status.getReasonPhrase())
                .codError(codError != null ? codError : "ERR-001")
                .msgError(msgError != null ? msgError : status.getReasonPhrase())
                .build();
    }
}
