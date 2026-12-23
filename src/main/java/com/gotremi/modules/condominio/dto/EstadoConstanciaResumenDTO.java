package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.UUID;

@Schema(description = "Resumen de disponibilidad para tramitar o descargar Constancia de No Adeudo en la vivienda")
public record EstadoConstanciaResumenDTO(
        boolean puedeSolicitar,
        boolean tieneConstanciaVigente,
        UUID constanciaVigenteId,
        String folioVigente,
        LocalDate fechaCorteVigente,
        String motivoBloqueo
) {}
