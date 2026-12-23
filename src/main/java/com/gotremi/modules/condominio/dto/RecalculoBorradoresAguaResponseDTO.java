package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.ModoCalculoTarifaAgua;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.math.BigDecimal;
import java.util.UUID;

@Builder
@Schema(description = "Resultado del recálculo masivo de lecturas de agua en BORRADOR con la tarifa vigente")
public record RecalculoBorradoresAguaResponseDTO(
        @Schema(description = "Año del período recalculado", example = "2026")
        Integer periodoAnio,

        @Schema(description = "Mes del período recalculado", example = "12")
        Integer periodoMes,

        @Schema(description = "Cantidad de lecturas en BORRADOR recalculadas", example = "42")
        int totalLecturasRecalculadas,

        @Schema(description = "UUID de la tarifa activa aplicada")
        UUID tarifaAplicadaId,

        @Schema(description = "Nombre de la tarifa activa aplicada", example = "Tarifa Agua Diciembre 2026")
        String tarifaAplicadaNombre,

        @Schema(description = "Modalidad de cálculo aplicada", example = "PERDIDA_SUBSIDIO")
        ModoCalculoTarifaAgua modoCalculoAplicado,

        @Schema(description = "Nuevo monto total estimado de facturación en el período", example = "23140.50")
        BigDecimal nuevoMontoTotalEstimado,

        @Schema(description = "Monto del recibo oficial en el macro-medidor (si existe)", example = "23100.00")
        BigDecimal montoReciboOficial,

        @Schema(description = "Diferencia entre el nuevo monto estimado y el recibo oficial", example = "40.50")
        BigDecimal diferenciaRecaudacionVsRecibo
) {
}
