package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.EstatusLecturaAgua;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Builder
@Schema(description = "Ítem de la hoja de captura mensual de agua con lectura anterior sugerida automáticamente")
public record HojaCapturaAguaItemDTO(
        @Schema(description = "UUID de la casa o unidad de área común")
        UUID casaId,

        @Schema(description = "Número o identificador de la unidad (ej. Casa 1, Caseta)")
        String numeroIdentificador,

        @Schema(description = "Calle o manzana")
        String calleManzana,

        @Schema(description = "Número de serie del medidor de agua")
        String numeroMedidorAgua,

        @Schema(description = "Indica si es área común (absorbe el condominio, no genera cargo al aprobar)")
        Boolean esAreaComun,

        @Schema(description = "Lectura anterior sugerida automáticamente del último período previo (null si es primera captura)")
        BigDecimal lecturaAnteriorSugeridaM3,

        @Schema(description = "Etiqueta del período del cual proviene la lectura anterior sugerida (ej. 2026-11)")
        String periodoLecturaAnterior,

        @Schema(description = "True si no existe lectura histórica previa para la unidad")
        boolean esPrimeraLectura,

        @Schema(description = "True si la unidad ya tiene captura registrada en el período consultado")
        boolean yaCapturadaEnPeriodo,

        @Schema(description = "UUID de la lectura existente en el período (si ya fue capturada)")
        UUID lecturaId,

        @Schema(description = "Fecha de toma de lectura registrada en el período (si ya fue capturada)")
        LocalDate fechaLectura,

        @Schema(description = "Lectura anterior registrada en el período (si ya fue capturada)")
        BigDecimal lecturaAnteriorM3,

        @Schema(description = "Lectura actual registrada en el período (si ya fue capturada)")
        BigDecimal lecturaActualM3,

        @Schema(description = "Consumo calculado en m3 (si ya fue capturada)")
        BigDecimal consumoM3,

        @Schema(description = "Monto total calculado (si ya fue capturada)")
        BigDecimal montoTotal,

        @Schema(description = "Estatus de la lectura en el período (BORRADOR / APROBADA)")
        EstatusLecturaAgua estatus,

        @Schema(description = "URL de fotografía del medidor (si ya fue capturada)")
        String fotoMedidorUrl
) {
}
