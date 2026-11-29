package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CatalogoConceptoEntity;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.MetodoPago;
import com.gotremi.modules.condominio.enums.TipoCargo;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Schema(description = "DTO de respuesta detallada de una cuenta por cobrar o cargo emitido")
public record CargoCasaResponseDTO(
        @Schema(description = "Identificador único del cargo")
        UUID id,

        @Schema(description = "Identificador del tenant / condominio")
        String tenantId,

        @Schema(description = "UUID de la casa asociada")
        UUID casaId,

        @Schema(description = "Número o identificador de la casa", example = "Casa 21-A")
        String numeroCasa,

        @Schema(description = "UUID del concepto del catálogo asociado (si aplica)")
        UUID conceptoId,

        @Schema(description = "Clave del concepto del catálogo asociado (ej. MTTO_ORD, MULTA_RUIDO)")
        String conceptoClave,

        @Schema(description = "Nombre oficial del concepto en el catálogo")
        String conceptoNombre,

        @Schema(description = "Tipo de cargo", example = "MTTO")
        TipoCargo tipoCargo,

        @Schema(description = "Identificador de referencia cruzada")
        UUID idReferencia,

        @Schema(description = "Concepto o descripción", example = "Mantenimiento ordinario Octubre 2026")
        String concepto,

        @Schema(description = "Año del período", example = "2026")
        Integer periodoAnio,

        @Schema(description = "Mes del período", example = "10")
        Integer periodoMes,

        @Schema(description = "Monto original", example = "1200.00")
        BigDecimal montoOriginal,

        @Schema(description = "Monto de recargos aplicados por mora", example = "60.00")
        BigDecimal montoRecargo,

        @Schema(description = "Monto de descuentos concedidos", example = "0.00")
        BigDecimal montoDescuento,

        @Schema(description = "Monto total liquidable", example = "1260.00")
        BigDecimal montoTotal,

        @Schema(description = "Monto ya abonado o amortizado", example = "1260.00")
        BigDecimal montoPagado,

        @Schema(description = "Monto pendiente de pago", example = "0.00")
        BigDecimal montoPendiente,

        @Schema(description = "Fecha de emisión", example = "2026-10-01")
        LocalDate fechaEmision,

        @Schema(description = "Fecha de vencimiento", example = "2026-10-10")
        LocalDate fechaVencimiento,

        @Schema(description = "Estatus actual del cargo", example = "PAGADO")
        EstatusCargo estatus,

        @Schema(description = "URL pública en Cloudflare R2 de la foto o video de evidencia")
        String evidenciaUrl,

        @Schema(description = "Fecha y hora en que el cargo fue liquidado en su totalidad (estatus PAGADO)")
        OffsetDateTime fechaPagoCompleto,

        @Schema(description = "Fecha de registro en el sistema")
        OffsetDateTime createdAt,

        @Schema(description = "UUID de la transacción de pago aprobada que amortizó o liquidó el cargo")
        UUID pagoId,

        @Schema(description = "Folio oficial de la transacción de pago asociada (ej. PAG-20261124-AD42E984)", example = "PAG-20261124-AD42E984")
        String folioPago,

        @Schema(description = "Método de pago con el que se liquidó o abonó el cargo (MERCADO_PAGO, SALDO_A_FAVOR, TRANSFERENCIA_SPEI, etc.)", example = "MERCADO_PAGO")
        MetodoPago metodoPago
) {
    public CargoCasaResponseDTO(
            UUID id,
            String tenantId,
            UUID casaId,
            String numeroCasa,
            UUID conceptoId,
            String conceptoClave,
            String conceptoNombre,
            TipoCargo tipoCargo,
            UUID idReferencia,
            String concepto,
            Integer periodoAnio,
            Integer periodoMes,
            BigDecimal montoOriginal,
            BigDecimal montoRecargo,
            BigDecimal montoDescuento,
            BigDecimal montoTotal,
            BigDecimal montoPagado,
            BigDecimal montoPendiente,
            LocalDate fechaEmision,
            LocalDate fechaVencimiento,
            EstatusCargo estatus,
            String evidenciaUrl,
            OffsetDateTime fechaPagoCompleto,
            OffsetDateTime createdAt
    ) {
        this(id, tenantId, casaId, numeroCasa, conceptoId, conceptoClave, conceptoNombre, tipoCargo, idReferencia, concepto, periodoAnio, periodoMes, montoOriginal, montoRecargo, montoDescuento, montoTotal, montoPagado, montoPendiente, fechaEmision, fechaVencimiento, estatus, evidenciaUrl, fechaPagoCompleto, createdAt, null, null, null);
    }

    public CargoCasaResponseDTO(
            UUID id,
            String tenantId,
            UUID casaId,
            String numeroCasa,
            UUID conceptoId,
            String conceptoClave,
            String conceptoNombre,
            TipoCargo tipoCargo,
            UUID idReferencia,
            String concepto,
            Integer periodoAnio,
            Integer periodoMes,
            BigDecimal montoOriginal,
            BigDecimal montoRecargo,
            BigDecimal montoDescuento,
            BigDecimal montoTotal,
            BigDecimal montoPagado,
            BigDecimal montoPendiente,
            LocalDate fechaEmision,
            LocalDate fechaVencimiento,
            EstatusCargo estatus,
            OffsetDateTime createdAt
    ) {
        this(id, tenantId, casaId, numeroCasa, conceptoId, conceptoClave, conceptoNombre, tipoCargo, idReferencia, concepto, periodoAnio, periodoMes, montoOriginal, montoRecargo, montoDescuento, montoTotal, montoPagado, montoPendiente, fechaEmision, fechaVencimiento, estatus, null, null, createdAt, null, null, null);
    }

    public CargoCasaResponseDTO(
            UUID id,
            String tenantId,
            UUID casaId,
            String numeroCasa,
            TipoCargo tipoCargo,
            UUID idReferencia,
            String concepto,
            Integer periodoAnio,
            Integer periodoMes,
            BigDecimal montoOriginal,
            BigDecimal montoRecargo,
            BigDecimal montoDescuento,
            BigDecimal montoTotal,
            BigDecimal montoPagado,
            BigDecimal montoPendiente,
            LocalDate fechaEmision,
            LocalDate fechaVencimiento,
            EstatusCargo estatus,
            OffsetDateTime createdAt
    ) {
        this(id, tenantId, casaId, numeroCasa, null, null, null, tipoCargo, idReferencia, concepto, periodoAnio, periodoMes, montoOriginal, montoRecargo, montoDescuento, montoTotal, montoPagado, montoPendiente, fechaEmision, fechaVencimiento, estatus, null, null, createdAt, null, null, null);
    }

    public static CargoCasaResponseDTO fromEntity(CargoCasaEntity entity) {
        return fromEntity(entity, null, null, null);
    }

    public static CargoCasaResponseDTO fromEntity(CargoCasaEntity entity, UUID pagoId, String folioPago, MetodoPago metodoPago) {
        if (entity == null) {
            return null;
        }
        CatalogoConceptoEntity concepto = entity.getCatalogoConcepto();
        return new CargoCasaResponseDTO(
                entity.getId(),
                entity.getTenantId(),
                entity.getCasa() != null ? entity.getCasa().getId() : null,
                entity.getCasa() != null ? entity.getCasa().getNumeroIdentificador() : null,
                concepto != null ? concepto.getId() : null,
                concepto != null ? concepto.getClave() : null,
                concepto != null ? concepto.getNombre() : null,
                entity.getTipoCargo(),
                entity.getIdReferencia(),
                entity.getConcepto(),
                entity.getPeriodoAnio(),
                entity.getPeriodoMes(),
                entity.getMontoOriginal(),
                entity.getMontoRecargo(),
                entity.getMontoDescuento(),
                entity.getMontoTotal(),
                entity.getMontoPagado(),
                entity.getMontoPendiente(),
                entity.getFechaEmision(),
                entity.getFechaVencimiento(),
                entity.getEstatus(),
                entity.getEvidenciaUrl(),
                entity.getFechaPagoCompleto(),
                entity.getCreatedAt(),
                pagoId,
                folioPago,
                metodoPago
        );
    }
}
