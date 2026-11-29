package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.entity.CatalogoConceptoEntity;
import com.gotremi.modules.condominio.enums.TipoCargo;

import java.math.BigDecimal;
import java.util.UUID;

public record ConceptoDisponibleResidenteDTO(
        UUID id,
        String clave,
        String nombre,
        String descripcion,
        TipoCargo tipoCargo,
        BigDecimal monto,
        String iconoUrl
) {
    public static ConceptoDisponibleResidenteDTO fromEntity(CatalogoConceptoEntity entity) {
        if (entity == null) return null;
        return new ConceptoDisponibleResidenteDTO(
                entity.getId(),
                entity.getClave(),
                entity.getNombre(),
                entity.getDescripcion(),
                entity.getTipoCargo(),
                entity.getMontoBase(),
                entity.getIconoUrl()
        );
    }
}
