package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.TipoRelacionUsuario;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

@Schema(description = "DTO para solicitar vinculación de un residente a una casa")
public record SolicitudResidenteRequestDTO(

        @NotNull(message = "El identificador de la casa es obligatorio.")
        @Schema(description = "UUID de la casa a la que se desea vincular")
        UUID casaId,

        @NotNull(message = "El tipo de relación o parentesco es obligatorio.")
        @Schema(description = "Relación con la propiedad (PROPIETARIO, COPROPIETARIO, INQUILINO, FAMILIAR, ARRENDATARIO)", example = "PROPIETARIO")
        TipoRelacionUsuario tipoRelacion,

        @Schema(description = "Indica si solicita registrarse como propietario principal", example = "true")
        Boolean esPropietarioPrincipal,

        @Size(max = 1000, message = "La URL del comprobante no puede exceder 1000 caracteres.")
        @Schema(description = "URL del documento o comprobante de acreditación subido a Cloudflare R2", example = "https://pub-r2.dev/comprobantes/escritura_21.pdf")
        String documentoAcreditacionUrl
) {}
