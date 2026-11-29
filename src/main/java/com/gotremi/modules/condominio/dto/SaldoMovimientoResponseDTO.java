package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.entity.SaldoCasaMovimientoEntity;
import com.gotremi.modules.condominio.enums.TipoMovimientoSaldo;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Schema(description = "DTO de respuesta para movimientos de la bolsa de saldo a favor")
public record SaldoMovimientoResponseDTO(
        @Schema(description = "Identificador único del movimiento")
        UUID id,

        @Schema(description = "Identificador del tenant")
        String tenantId,

        @Schema(description = "UUID de la casa")
        UUID casaId,

        @Schema(description = "Número o identificador de la casa", example = "Casa 21-A")
        String numeroCasa,

        @Schema(description = "Tipo de movimiento (ABONO, CARGO, AJUSTE, DEVOLUCION)", example = "ABONO")
        TipoMovimientoSaldo tipoMovimiento,

        @Schema(description = "Monto del movimiento", example = "3000.00")
        BigDecimal monto,

        @Schema(description = "Saldo que tenía antes de la operación", example = "0.00")
        BigDecimal saldoAnterior,

        @Schema(description = "Nuevo saldo disponible tras la operación", example = "3000.00")
        BigDecimal saldoNuevo,

        @Schema(description = "Motivo del movimiento", example = "Abono por SPEI conciliado")
        String motivo,

        @Schema(description = "UUID del pago asociado si aplica")
        UUID pagoId,

        @Schema(description = "UUID del cargo liquidado si aplica")
        UUID cargoCasaId,

        @Schema(description = "Indica si este abono fue posteriormente anulado/reversado", example = "false")
        Boolean esReversado,

        @Schema(description = "UUID del movimiento origen en caso de reversa o ajuste")
        UUID movimientoOrigenId,

        @Schema(description = "URL del comprobante o documento de respaldo")
        String comprobanteUrl,

        @Schema(description = "Fecha exacta del movimiento")
        OffsetDateTime fechaMovimiento
) {
    public static SaldoMovimientoResponseDTO fromEntity(SaldoCasaMovimientoEntity entity) {
        if (entity == null) {
            return null;
        }
        return new SaldoMovimientoResponseDTO(
                entity.getId(),
                entity.getTenantId(),
                entity.getCasa() != null ? entity.getCasa().getId() : null,
                entity.getCasa() != null ? entity.getCasa().getNumeroIdentificador() : null,
                entity.getTipoMovimiento(),
                entity.getMonto(),
                entity.getSaldoAnterior(),
                entity.getSaldoNuevo(),
                entity.getMotivo(),
                entity.getPagoId(),
                entity.getCargoCasaId(),
                entity.getEsReversado(),
                entity.getMovimientoOrigenId(),
                entity.getComprobanteUrl(),
                entity.getFechaMovimiento()
        );
    }
}
