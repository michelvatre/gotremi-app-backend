package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.TipoMovimientoInventarioDispositivo;
import lombok.Builder;

import java.time.OffsetDateTime;
import java.util.UUID;

@Builder
public record InventarioMovimientoResponseDTO(
        UUID id,
        UUID inventarioId,
        UUID conceptoId,
        String claveConcepto,
        String nombreConcepto,
        TipoMovimientoInventarioDispositivo tipoMovimiento,
        Integer cantidad,
        Integer stockFisicoAnterior,
        Integer stockFisicoNuevo,
        Integer stockReservadoAnterior,
        Integer stockReservadoNuevo,
        UUID solicitudId,
        UUID dispositivoId,
        String motivo,
        OffsetDateTime createdAt,
        UUID createdBy
) {
}
