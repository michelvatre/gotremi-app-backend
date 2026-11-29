package com.gotremi.core.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Envoltorio unificado homologado para respuestas exitosas")
public class ApiResponse<T> {

    @Schema(description = "Payload principal con la información de respuesta")
    private T data;

    @Schema(description = "Metadatos y notificación de la operación")
    private NotificacionDTO notificacion;

    public static <T> ApiResponse<T> success(T data, String codError, String msgError) {
        return ApiResponse.<T>builder()
                .data(data)
                .notificacion(NotificacionDTO.success(codError, msgError))
                .build();
    }

    public static <T> ApiResponse<T> success(T data) {
        return success(data, "OP-000", "Operación realizada exitosamente.");
    }

    public static <T> ApiResponse<T> created(T data, String codError, String msgError) {
        return ApiResponse.<T>builder()
                .data(data)
                .notificacion(NotificacionDTO.created(codError, msgError))
                .build();
    }

    public static <T> ApiResponse<T> created(T data) {
        return created(data, "OP-000", "Recurso creado exitosamente.");
    }
}
