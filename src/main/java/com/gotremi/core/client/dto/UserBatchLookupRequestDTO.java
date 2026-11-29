package com.gotremi.core.client.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;

@Schema(description = "Petición por lote para consulta de múltiples usuarios")
public record UserBatchLookupRequestDTO(
        @NotEmpty(message = "La lista de identificadores no puede estar vacía")
        @Size(max = 100, message = "No se pueden consultar más de 100 identificadores por lote")
        @Schema(description = "Conjunto de UUIDs a consultar")
        Set<UUID> ids
) {}
