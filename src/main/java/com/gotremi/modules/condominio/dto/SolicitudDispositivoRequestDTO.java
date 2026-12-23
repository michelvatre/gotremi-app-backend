package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.TipoDispositivoAcceso;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SolicitudDispositivoRequestDTO {

    @NotNull(message = "El ID de la casa es obligatorio")
    private UUID casaId;

    @NotNull(message = "El tipo de dispositivo es obligatorio")
    private TipoDispositivoAcceso tipoDispositivo;

    @Schema(description = "UUID opcional del concepto activo del catálogo (tipoCargo=SOLICITUD_TAG) para resolver la tarifa oficial sin depender de clave fija")
    private UUID conceptoId;

    @NotNull(message = "La cantidad es obligatoria")
    @Min(value = 1, message = "La cantidad mínima es 1")
    @Builder.Default
    private Integer cantidad = 1;

    @DecimalMin(value = "0.00", message = "El costo no puede ser negativo")
    @Digits(integer = 8, fraction = 2, message = "Máximo 2 decimales para el costo")
    @Schema(description = "Costo unitario opcional de respaldo cuando no exista concepto en catálogo; si se envía conceptoId o existe en catálogo, el backend impone montoBase oficial")
    private BigDecimal costoUnitario;

    private String motivo;

    public SolicitudDispositivoRequestDTO(
            UUID casaId,
            TipoDispositivoAcceso tipoDispositivo,
            Integer cantidad,
            BigDecimal costoUnitario,
            String motivo) {
        this(casaId, tipoDispositivo, null, cantidad, costoUnitario, motivo);
    }
}
