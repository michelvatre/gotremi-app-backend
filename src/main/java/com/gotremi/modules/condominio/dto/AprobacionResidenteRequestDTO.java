package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "DTO para resolución (aprobación o rechazo) de solicitud de residente")
public record AprobacionResidenteRequestDTO(

        @NotNull(message = "Debe indicar si aprueba (true) o rechaza (false) la solicitud.")
        @Schema(description = "True para aprobar el acceso, False para rechazar", example = "true")
        Boolean aprobado,

        @Size(max = 500, message = "El motivo de rechazo no puede exceder 500 caracteres.")
        @Schema(description = "Motivo de rechazo en caso de denegar la vinculación", example = "Comprobante de domicilio no coincide con el predio.")
        String motivoRechazo
) {}
