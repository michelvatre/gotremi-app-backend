package com.gotremi.modules.condominio.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Contadores de solicitudes y tareas operativas pendientes de resolución administrativa")
public record PendientesAtencionDTO(
        @Schema(description = "Solicitudes de vinculación de residentes pendientes", example = "4")
        long solicitudesResidentes,

        @Schema(description = "Solicitudes de compra o asignación de tags/controles pendientes", example = "2")
        long solicitudesDispositivos,

        @Schema(description = "Pagos registrados pendientes de comprobación o conciliación bancaria", example = "5")
        long pagosPendientesConciliacion,

        @Schema(description = "Multas aplicadas pendientes de cobro", example = "3")
        long multasPendientes,

        @Schema(description = "Reservaciones de amenidades pendientes de autorización", example = "2")
        long reservasAmenidadesPendientes,

        @Schema(description = "Solicitudes de Constancia de No Adeudo pendientes de aprobación", example = "1")
        long constanciasNoAdeudoPendientes,

        @Schema(description = "Tipos de dispositivo (Tags/Controles) con alerta de stock bajo", example = "1")
        long dispositivosStockBajo,

        @Schema(description = "Lecturas individuales de agua en BORRADOR pendientes de aprobar en el período", example = "6")
        long lecturasAguaBorradorMes
) {}
