package com.gotremi.modules.condominio.dto;

import com.gotremi.core.client.dto.UserSummaryDTO;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.UsuarioCasaEntity;
import com.gotremi.modules.condominio.enums.EstatusAprobacion;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.TipoRelacionUsuario;
import com.gotremi.modules.condominio.enums.TipoUnidad;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Schema(description = "DTO de respuesta para vinculación de residente con casa")
public record UsuarioCasaResponseDTO(
        @Schema(description = "Identificador único de la vinculación")
        UUID id,

        @Schema(description = "Identificador del tenant / condominio")
        String tenantId,

        @Schema(description = "UUID del usuario solicitante")
        UUID usuarioId,

        @Schema(description = "Información resumida y enriquecida del usuario solicitante")
        UserSummaryDTO usuario,

        @Schema(description = "UUID de la casa")
        UUID casaId,

        @Schema(description = "Número o identificador de la casa", example = "Casa 21-A")
        String numeroCasa,

        @Schema(description = "Calle o manzana de la casa", example = "Av. Los Sauces Mz 4")
        String calleManzana,

        @Schema(description = "Tipo de unidad residencial", example = "CASA")
        TipoUnidad tipoUnidad,

        @Schema(description = "Saldo a favor prepagado en monedero", example = "3000.00")
        BigDecimal saldoAFavor,

        @Schema(description = "Monto total de adeudos vencidos y pendientes", example = "0.00")
        BigDecimal totalAdeudo,

        @Schema(description = "Estatus operativo de la casa", example = "ACTIVA")
        EstatusCasa estatusCasa,

        @Schema(description = "Tipo de relación con la propiedad", example = "PROPIETARIO")
        TipoRelacionUsuario tipoRelacion,

        @Schema(description = "Es propietario principal de la casa", example = "true")
        Boolean esPropietarioPrincipal,

        @Schema(description = "Indica si es la casa favorita o predeterminada del usuario", example = "true")
        Boolean esFavorita,

        @Schema(description = "Información del propietario principal / dueño de la casa (o null si aún no cuenta con uno asignado)")
        UserSummaryDTO propietario,

        @Schema(description = "Estatus actual de aprobación", example = "APROBADO_DUENO")
        EstatusAprobacion estatusAprobacion,

        @Schema(description = "URL del comprobante de acreditación")
        String documentoAcreditacionUrl,

        @Schema(description = "UUID del usuario que aprobó la solicitud")
        UUID aprobadoPorUsuarioId,

        @Schema(description = "Información resumida y enriquecida del usuario aprobador")
        UserSummaryDTO aprobadoPorUsuario,

        @Schema(description = "Fecha de aprobación")
        OffsetDateTime fechaAprobacion,

        @Schema(description = "Motivo de rechazo si aplica")
        String motivoRechazo,

        @Schema(description = "Fecha de registro de la solicitud")
        OffsetDateTime createdAt
) {
    public static UsuarioCasaResponseDTO fromEntity(
            UsuarioCasaEntity entity,
            UserSummaryDTO usuario,
            UserSummaryDTO propietario,
            UserSummaryDTO aprobadoPorUsuario
    ) {
        return fromEntity(entity, usuario, propietario, aprobadoPorUsuario, null);
    }

    public static UsuarioCasaResponseDTO fromEntity(
            UsuarioCasaEntity entity,
            UserSummaryDTO usuario,
            UserSummaryDTO propietario,
            UserSummaryDTO aprobadoPorUsuario,
            BigDecimal totalAdeudoConsolidado
    ) {
        if (entity == null) {
            return null;
        }
        CasaEntity casa = entity.getCasa();
        boolean esAprobado = entity.getEstatusAprobacion() == EstatusAprobacion.APROBADO_DUENO
                || entity.getEstatusAprobacion() == EstatusAprobacion.APROBADO_ADMIN;
        BigDecimal saldoAFavor = (esAprobado && casa != null && casa.getSaldoAFavor() != null)
                ? casa.getSaldoAFavor()
                : (esAprobado ? BigDecimal.ZERO : null);
        BigDecimal adeudoBase = totalAdeudoConsolidado != null
                ? totalAdeudoConsolidado
                : (casa != null ? casa.getTotalAdeudo() : null);
        BigDecimal totalAdeudo = (esAprobado && adeudoBase != null)
                ? adeudoBase
                : (esAprobado ? BigDecimal.ZERO : null);

        return new UsuarioCasaResponseDTO(
                entity.getId(),
                entity.getTenantId(),
                entity.getUsuarioId(),
                usuario,
                casa != null ? casa.getId() : null,
                casa != null ? casa.getNumeroIdentificador() : null,
                casa != null ? casa.getCalleManzana() : null,
                casa != null ? casa.getTipoUnidad() : null,
                saldoAFavor,
                totalAdeudo,
                casa != null ? casa.getEstatus() : null,
                entity.getTipoRelacion(),
                entity.getEsPropietarioPrincipal(),
                Boolean.TRUE.equals(entity.getEsFavorita()),
                propietario,
                entity.getEstatusAprobacion(),
                entity.getDocumentoAcreditacionUrl(),
                entity.getAprobadoPorUsuarioId(),
                aprobadoPorUsuario,
                entity.getFechaAprobacion(),
                entity.getMotivoRechazo(),
                entity.getCreatedAt()
        );
    }

    public static UsuarioCasaResponseDTO fromEntity(UsuarioCasaEntity entity, UserSummaryDTO usuario, UserSummaryDTO aprobadoPorUsuario) {
        return fromEntity(entity, usuario, null, aprobadoPorUsuario, null);
    }

    public static UsuarioCasaResponseDTO fromEntity(
            UsuarioCasaEntity entity,
            UserSummaryDTO usuario,
            UserSummaryDTO aprobadoPorUsuario,
            BigDecimal totalAdeudoConsolidado
    ) {
        return fromEntity(entity, usuario, null, aprobadoPorUsuario, totalAdeudoConsolidado);
    }

    public static UsuarioCasaResponseDTO fromEntity(UsuarioCasaEntity entity) {
        return fromEntity(entity, null, null, null, null);
    }
}
