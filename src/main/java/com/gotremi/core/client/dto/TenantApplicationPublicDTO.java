package com.gotremi.core.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TenantApplicationPublicDTO(
        String nombre,
        String descripcion,
        String alias,
        String clientId,
        String logoUrl,
        String iconoUrl,
        Boolean activo
) {
}
