package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.TipoRelacionUsuario;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "DTO para actualizar los datos o rol de una vinculación de residente")
public record UsuarioCasaActualizacionRequestDTO(

        @NotNull(message = "El tipo de relación es obligatorio.")
        @Schema(description = "Tipo de relación con la casa (PROPIETARIO, COPROPIETARIO, ARRENDATARIO, FAMILIAR, INVITADO)", example = "COPROPIETARIO")
        TipoRelacionUsuario tipoRelacion,

        @Schema(description = "Indica si es el propietario principal de la vivienda", example = "false")
        Boolean esPropietarioPrincipal,

        @Size(max = 1000, message = "La URL del comprobante no puede superar 1000 caracteres.")
        @Schema(description = "URL del documento probatorio o comprobante actualizado", example = "https://r2.gotremi.com/condo-1/escritura_actualizada.pdf")
        String documentoAcreditacionUrl
) {}
