package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.entity.CatalogoConceptoEntity;
import com.gotremi.modules.condominio.enums.FrecuenciaConcepto;
import com.gotremi.modules.condominio.enums.TipoCargo;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record CatalogoConceptoResponseDTO(
        UUID id,
        String tenantId,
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
        Boolean activo,
        Boolean requiereInventario,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        UUID createdBy,
        UUID updatedBy
) {
    public static CatalogoConceptoResponseDTO fromEntity(CatalogoConceptoEntity entity) {
        if (entity == null) return null;
        return new CatalogoConceptoResponseDTO(
                entity.getId(),
                entity.getTenantId(),
                entity.getClave(),
                entity.getNombre(),
                entity.getDescripcion(),
                entity.getTipoCargo(),
                entity.getMontoBase(),
                entity.getEsMontoEditable(),
                entity.getEsRecurrente(),
                entity.getFrecuencia(),
                entity.getDiaCorteSugerido(),
                entity.getDiasParaVencimiento(),
                entity.getPermiteSolicitudResidente(),
                entity.getIconoUrl(),
                entity.getActivo(),
                entity.getRequiereInventario(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getCreatedBy(),
                entity.getUpdatedBy()
        );
    }
}
