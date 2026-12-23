package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

import java.util.List;

@Schema(description = "Datos opcionales al confirmar la entrega física de dispositivos solicitados")
public record EntregaSolicitudDispositivoRequestDTO(

        @Schema(description = "Lista opcional de códigos/series RFID físicos entregados para asignarlos automáticamente en estatus ACTIVO a la vivienda")
        List<String> numerosSerieCodigo,

        @Size(max = 255, message = "La descripción de asignación no debe exceder 255 caracteres.")
        @Schema(description = "Descripción o nota compartida para los dispositivos asignados al entregar", example = "Entregado en administración")
        String descripcionAsignacion
) {
}
