package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Schema(description = "DTO integral 360° para el dashboard principal y centro de transparencia del residente")
public record DashboardResidenteDTO(
        @Schema(description = "Identificador único de la casa")
        UUID casaId,

        @Schema(description = "Número identificador de la casa", example = "Casa 21")
        String numeroCasa,

        @Schema(description = "Año consultado para las gráficas comparativas", example = "2026")
        int anio,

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

        @Schema(description = "Transparencia financiera del condominio: saldo real acumulado, mes actual y últimos 6 meses")
        TransparenciaFinancieraCondominioDTO transparenciaCondominio,

        @Schema(description = "Detector inteligente de fuga o consumo atípico para la vivienda seleccionada")
        AlertaFugaCasaDTO alertaFugaCasa,

        @Schema(description = "Gráfica comparativa mensual de agua (año actual vs año anterior, 12 meses)")
        List<ConsumoAguaComparativoMesDTO> consumoAguaComparativoAnual,

        @Schema(description = "Disponibilidad de Constancia de No Adeudo para acceso rápido")
        EstadoConstanciaResumenDTO estadoConstanciaNoAdeudo,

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

        @Schema(description = "Últimas 12 lecturas aprobadas de agua de la vivienda")
        List<HistorialConsumoAguaMesDTO> historialConsumoAgua,

        @Schema(description = "Próximas reservaciones aprobadas/vigentes de la vivienda")
        List<ReservaAmenidadResponseDTO> proximasReservas,

        @Schema(description = "Calendario comunitario de próximos eventos en amenidades del condominio (sin PII)")
        List<EventoCalendarioAmenidadDTO> calendarioAmenidadesProximas,

        @Schema(description = "Últimos documentos oficiales públicos publicados por el condominio")
        List<DocumentoCondominioDTO> documentosRecientes
) {}
