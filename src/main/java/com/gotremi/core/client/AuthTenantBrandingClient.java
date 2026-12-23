package com.gotremi.core.client;

import com.gotremi.core.client.dto.TenantApplicationPublicDTO;
import com.gotremi.core.response.ApiResponse;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

@HttpExchange("/api/v1/public/aplicaciones")
public interface AuthTenantBrandingClient {

    @GetExchange("/by-client-id")
    ApiResponse<TenantApplicationPublicDTO> obtenerPorClientId(@RequestParam("clientId") String clientId);
}
