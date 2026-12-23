package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.EstatusMulta;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

@Schema(description = "Criterios de filtrado avanzado para consultas paginadas de multas")
public record MultaFiltroDTO(
        @Schema(description = "UUID de la casa a filtrar (en /mis-multas se valida pertenencia anti-IDOR)")
        UUID casaId,

        @Schema(description = "Estatus de la multa")
        EstatusMulta estatus,

        @Schema(description = "Filtro parcial o exacto por categoría, clave o nombre del concepto")
        String categoriaMulta,

        @Schema(description = "Búsqueda libre en motivo, categoría, clave/nombre de concepto o número de casa")
        String search,

        @Schema(description = "Fecha/hora inicial ISO-8601 (yyyy-MM-dd, yyyy-MM-dd'T'HH:mm[:ss] o con offset)")
        String fechaInicio,

        @Schema(description = "Fecha/hora final ISO-8601 (yyyy-MM-dd, yyyy-MM-dd'T'HH:mm[:ss] o con offset)")
        String fechaFin,

        @Schema(description = "Campo de fecha sobre el cual filtrar: fechaIncidencia (default) o createdAt", defaultValue = "fechaIncidencia")
        String campoFecha
) {
}
