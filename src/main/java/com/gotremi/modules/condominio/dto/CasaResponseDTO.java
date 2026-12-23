package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.TipoUnidad;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Schema(description = "DTO de respuesta con el detalle de la unidad residencial")
public record CasaResponseDTO(
        @Schema(description = "Identificador único de la casa")
        UUID id,

        @Schema(description = "Identificador del tenant / condominio")
        String tenantId,

        @Schema(description = "Número o identificador de la casa", example = "Casa 21-A")
        String numeroIdentificador,

        @Schema(description = "Calle o manzana", example = "Av. Los Sauces Mz 4")
        String calleManzana,

        @Schema(description = "Tipo de unidad", example = "CASA")
        TipoUnidad tipoUnidad,

        @Schema(description = "Metros cuadrados", example = "145.50")
        BigDecimal metrosCuadrados,

        @Schema(description = "Número de serie del medidor de agua", example = "MED-2026-SAU-021")
        String numeroMedidorAgua,

        @Schema(description = "Saldo a favor prepagado en monedero", example = "3000.00")
        BigDecimal saldoAFavor,

        @Schema(description = "Monto total de adeudos vencidos y pendientes", example = "0.00")
        BigDecimal totalAdeudo,

        @Schema(description = "Estatus operativo de la casa", example = "ACTIVA")
        EstatusCasa estatus,

        @Schema(description = "Indica si la unidad es un área común del condominio", example = "false")
        Boolean esAreaComun,

        @Schema(description = "Fecha de registro")
        OffsetDateTime createdAt,

        @Schema(description = "Fecha de última actualización")
        OffsetDateTime updatedAt
) {
    public static CasaResponseDTO fromEntity(CasaEntity entity) {
        return fromEntity(entity, null);
    }

    public static CasaResponseDTO fromEntity(CasaEntity entity, BigDecimal totalAdeudoConsolidado) {
        if (entity == null) {
            return null;
        }
        BigDecimal adeudoFinal = totalAdeudoConsolidado != null ? totalAdeudoConsolidado : entity.getTotalAdeudo();
        return new CasaResponseDTO(
                entity.getId(),
                entity.getTenantId(),
                entity.getNumeroIdentificador(),
                entity.getCalleManzana(),
                entity.getTipoUnidad(),
                entity.getMetrosCuadrados(),
                entity.getNumeroMedidorAgua(),
                entity.getSaldoAFavor(),
                adeudoFinal,
                entity.getEstatus(),
                Boolean.TRUE.equals(entity.getEsAreaComun()),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
