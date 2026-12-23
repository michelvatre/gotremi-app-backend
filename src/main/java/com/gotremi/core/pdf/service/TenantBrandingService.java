package com.gotremi.core.pdf.service;

import com.gotremi.core.pdf.dto.TenantBrandingDTO;

public interface TenantBrandingService {

    TenantBrandingDTO obtenerBranding(String tenantId);
}
