package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.entity.ReglaMorosidadEntity;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Schema(description = "DTO de respuesta para reglas de morosidad")
public record ReglaMorosidadResponseDTO(
        @Schema(description = "Identificador único de la regla")
        UUID id,

        @Schema(description = "Identificador del tenant")
        String tenantId,

        @Schema(description = "UUID de la casa si es regla personalizada")
        UUID casaId,

        @Schema(description = "Número o identificador de la casa")
        String numeroCasa,

        @Schema(description = "Porcentaje de recargo mensual", example = "5.00")
        BigDecimal porcentajeRecargoMensual,

        @Schema(description = "Monto fijo de recargo", example = "0.00")
        BigDecimal montoFijoRecargo,

        @Schema(description = "Días de gracia", example = "10")
        Integer diasGracia,

        @Schema(description = "Tipo de cálculo", example = "PORCENTAJE_SALDO")
        String tipoCalculo,

        @Schema(description = "Aplica recargo automático", example = "true")
        Boolean aplicaRecargoAutomatico,

        @Schema(description = "Motivo de la regla personalizada")
        String motivoPersonalizacion,

        @Schema(description = "Regla activa", example = "true")
        Boolean activo,

        @Schema(description = "Fecha de registro")
        OffsetDateTime createdAt
) {
    public static ReglaMorosidadResponseDTO fromEntity(ReglaMorosidadEntity entity) {
        if (entity == null) {
            return null;
        }
        return new ReglaMorosidadResponseDTO(
                entity.getId(),
                entity.getTenantId(),
                entity.getCasa() != null ? entity.getCasa().getId() : null,
                entity.getCasa() != null ? entity.getCasa().getNumeroIdentificador() : "GLOBAL_TENANT",
                entity.getPorcentajeRecargoMensual(),
                entity.getMontoFijoRecargo(),
                entity.getDiasGracia(),
                entity.getTipoCalculo(),
                entity.getAplicaRecargoAutomatico(),
                entity.getMotivoPersonalizacion(),
                entity.getActivo(),
                entity.getCreatedAt()
        );
    }
}
