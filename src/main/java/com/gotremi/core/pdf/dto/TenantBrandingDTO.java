package com.gotremi.core.pdf.dto;

public record TenantBrandingDTO(
        String condominioNombre,
        String logoBase64
) {
    public static final TenantBrandingDTO DEFAULT = new TenantBrandingDTO("Condominio Residencial", null);
}
