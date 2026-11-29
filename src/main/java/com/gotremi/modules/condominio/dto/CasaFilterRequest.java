package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.EstatusCasa;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Criterios de filtrado para consulta de casas")
public class CasaFilterRequest {

    @Schema(description = "Búsqueda general por coincidencia en número identificador o calle/manzana", example = "21-A")
    private String filtroTexto;

    @Schema(description = "Búsqueda alternativa o término general", example = "21-A")
    private String query;

    @Schema(description = "Filtro por estatus de la casa (ACTIVA, INACTIVA, SUSPENDIDA)", example = "ACTIVA")
    private EstatusCasa estatus;

    public String obtenerFiltroTextoEfectivo() {
        if (filtroTexto != null && !filtroTexto.isBlank()) {
            return filtroTexto.trim();
        }
        if (query != null && !query.isBlank()) {
            return query.trim();
        }
        return null;
    }
}
