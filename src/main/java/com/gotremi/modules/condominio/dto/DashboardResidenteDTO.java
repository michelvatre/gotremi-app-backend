package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Schema(description = "DTO integral 360° para el dashboard principal del residente")
public record DashboardResidenteDTO(
        @Schema(description = "Identificador único de la casa")
        UUID casaId,

        @Schema(description = "Número identificador de la casa", example = "Casa 21")
        String numeroCasa,

        @Schema(description = "Adeudo total acumulado de la casa", example = "1200.00")
        BigDecimal totalAdeudo,

        @Schema(description = "Saldo a favor disponible", example = "500.00")
        BigDecimal saldoAFavor,

        @Schema(description = "Estatus de cumplimiento de la casa (AL_CORRIENTE, CON_ADEUDO, MOROSO)", example = "AL_CORRIENTE")
        String estatusMorosidad,

        @Schema(description = "Días de gracia configurados para el condominio", example = "10")
        Integer diasGracia,

        @Schema(description = "Detalle del cargo más próximo a vencer")
        CargoCasaResponseDTO proximoCargoPorVencer,

        @Schema(description = "Habitantes y vinculaciones activas en la vivienda")
        List<UsuarioCasaResponseDTO> habitantes,

        @Schema(description = "Dispositivos y tags RFID activos asignados a la casa")
        List<AccesoDispositivoDTO> dispositivos,

        @Schema(description = "Últimos cargos emitidos para la casa")
        List<CargoCasaResponseDTO> ultimosCargos,

        @Schema(description = "Últimos pagos conciliados registrados")
        List<PagoResponseDTO> ultimosPagos,

        @Schema(description = "Serie de tiempo anual de pagos para gráfica mensual")
        List<HistorialPagoMesDTO> historialPagosAnual,

        @Schema(description = "Serie de tiempo histórica de consumo de agua en m3")
        List<HistorialConsumoAguaMesDTO> historialConsumoAgua,

        @Schema(description = "Próximas reservaciones de áreas comunes de la casa")
        List<ReservaAmenidadResponseDTO> proximasReservas
) {}
