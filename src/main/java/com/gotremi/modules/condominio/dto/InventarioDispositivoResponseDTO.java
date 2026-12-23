package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.TipoCargo;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Builder
public record InventarioDispositivoResponseDTO(
        UUID id,
        UUID conceptoId,
        String claveConcepto,
        String nombreConcepto,
        TipoCargo tipoCargo,
        BigDecimal montoBase,
        Integer stockFisico,
        Integer stockReservado,
        Integer stockDisponible,
        Integer stockMinimoAlerta,
        Boolean enAlertaStockBajo,
        Boolean agotado,
        Boolean controlarStock,
        Boolean activo,
        String notas,
        OffsetDateTime updatedAt
) {
}
