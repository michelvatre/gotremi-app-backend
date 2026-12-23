package com.gotremi.modules.condominio.dto;

import lombok.Builder;

import java.math.BigDecimal;
import java.util.UUID;

@Builder
public record DisponibilidadDispositivoDTO(
        UUID conceptoId,
        String claveConcepto,
        String nombreConcepto,
        BigDecimal montoBase,
        Boolean controlarStock,
        Boolean disponible,
        Integer cantidadDisponible,
        String mensajeDisponibilidad
) {
}
