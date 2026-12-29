package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.FrecuenciaConcepto;
import com.gotremi.modules.condominio.enums.TipoCargo;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CatalogoConceptoRequestDTO(
        @NotBlank(message = "La clave del concepto es obligatoria")
        @Size(max = 50, message = "La clave no puede exceder 50 caracteres")
        @Pattern(regexp = "^[A-Z0-9_]+$", message = "La clave debe contener solo mayúsculas, números y guiones bajos (ej. MTTO_ORD)")
        String clave,

        @NotBlank(message = "El nombre del concepto es obligatorio")
        @Size(max = 150, message = "El nombre no puede exceder 150 caracteres")
        String nombre,

        String descripcion,

        @NotNull(message = "El tipo de cargo es obligatorio")
        TipoCargo tipoCargo,

        @NotNull(message = "El monto base es obligatorio")
        @DecimalMin(value = "0.00", message = "El monto base no puede ser negativo")
        BigDecimal montoBase,

        Boolean esMontoEditable,

        Boolean esRecurrente,

        FrecuenciaConcepto frecuencia,

        @Min(value = 1, message = "El día de corte debe estar entre 1 y 31")
        @Max(value = 31, message = "El día de corte debe estar entre 1 y 31")
        Integer diaCorteSugerido,

        Integer diasParaVencimiento,

        Boolean permiteSolicitudResidente,

        String iconoUrl,

        Boolean activo,

        Boolean requiereInventario
) {
    public CatalogoConceptoRequestDTO(
            String clave,
            String nombre,
            String descripcion,
            TipoCargo tipoCargo,
            BigDecimal montoBase,
            Boolean esMontoEditable,
            Boolean esRecurrente,
            FrecuenciaConcepto frecuencia,
            Integer diaCorteSugerido,
            Integer diasParaVencimiento,
            Boolean permiteSolicitudResidente,
            String iconoUrl,
            Boolean activo
    ) {
        this(clave, nombre, descripcion, tipoCargo, montoBase, esMontoEditable, esRecurrente,
                frecuencia, diaCorteSugerido, diasParaVencimiento, permiteSolicitudResidente,
                iconoUrl, activo, null);
    }
}
