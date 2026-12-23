package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.TipoUnidad;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Schema(description = "DTO para registro o actualización de unidad residencial")
public record CasaRequestDTO(

        @NotBlank(message = "El número identificador de la casa es obligatorio.")
        @Size(min = 1, max = 50, message = "El número identificador debe tener entre 1 y 50 caracteres.")
        @Pattern(regexp = "^[A-Za-z0-9\\-\\s#./]+$", message = "El número identificador contiene caracteres no permitidos.")
        @Schema(description = "Número o nomenclatura de la casa/departamento", example = "Casa 21-A")
        String numeroIdentificador,

        @Size(max = 100, message = "La calle o manzana no puede exceder 100 caracteres.")
        @Schema(description = "Calle, privada o manzana dentro del condominio", example = "Av. Los Sauces Mz 4")
        String calleManzana,

        @NotNull(message = "El tipo de unidad residencial es obligatorio.")
        @Schema(description = "Tipo de inmueble", example = "CASA")
        TipoUnidad tipoUnidad,

        @DecimalMin(value = "0.00", message = "Los metros cuadrados no pueden ser negativos.")
        @Digits(integer = 8, fraction = 2, message = "Formato numérico inválido para metros cuadrados.")
        @Schema(description = "Metros cuadrados de construcción o terreno", example = "145.50")
        BigDecimal metrosCuadrados,

        @Size(max = 50, message = "El número de medidor no puede exceder 50 caracteres.")
        @Schema(description = "Número de serie o placa del medidor de agua", example = "MED-2026-SAU-021")
        String numeroMedidorAgua,

        @Schema(description = "Estado operativo de la casa", example = "ACTIVA")
        EstatusCasa estatus,

        @Schema(description = "Indica si la unidad es un área común (ej. Caseta, Casa Club) cuyo consumo de agua absorbe el condominio sin generar cargos ni permitir residentes", example = "false", defaultValue = "false")
        Boolean esAreaComun
) {
    public CasaRequestDTO(
            String numeroIdentificador,
            String calleManzana,
            TipoUnidad tipoUnidad,
            BigDecimal metrosCuadrados,
            String numeroMedidorAgua,
            EstatusCasa estatus
    ) {
        this(numeroIdentificador, calleManzana, tipoUnidad, metrosCuadrados, numeroMedidorAgua, estatus, false);
    }
}
