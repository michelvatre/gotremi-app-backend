package com.gotremi.modules.condominio.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConstanciaConfigDTO {

    private UUID id;

    @NotBlank(message = "La razón social o asociación civil es obligatoria")
    @Size(max = 250)
    private String razonSocial;

    @Size(max = 20)
    private String rfc;

    @Size(max = 400)
    private String domicilioFiscal;

    @NotBlank(message = "La ciudad y estado son obligatorios")
    @Size(max = 150)
    @Builder.Default
    private String ciudadEstado = "Santiago de Querétaro, Querétaro";

    @Size(max = 50)
    private String telefonoContacto;

    @Size(max = 150)
    private String correoContacto;

    @NotBlank(message = "El título del documento es obligatorio")
    @Size(max = 150)
    @Builder.Default
    private String tituloDocumento = "CONSTANCIA DE NO ADEUDO";

    @NotBlank(message = "El cuerpo editable de la plantilla es obligatorio")
    private String cuerpoPlantilla;

    private String piePagina;

    @DecimalMin(value = "0.00", message = "El costo de expedición debe ser mayor o igual a 0.00")
    @Builder.Default
    private BigDecimal costoExpedicion = BigDecimal.ZERO;

    @Size(max = 300)
    private String urlBaseVerificacion;

    private List<String> placeholdersDisponibles;

    private OffsetDateTime updatedAt;
}
