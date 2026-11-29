package com.gotremi.core.client;

import com.gotremi.core.client.dto.M2mRoleSyncRequestDTO;
import com.gotremi.core.client.dto.M2mRoleSyncResponseDTO;
import com.gotremi.core.response.ApiResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

import java.util.UUID;

@HttpExchange("/api/v1/internal/m2m/tenants")
public interface AuthM2mRoleSyncClient {

    @PostExchange("/{tenantIdentifier}/usuarios/{idUsuario}/roles/sync")
    ApiResponse<M2mRoleSyncResponseDTO> sincronizarRol(
            @PathVariable("tenantIdentifier") String tenantIdentifier,
            @PathVariable("idUsuario") UUID idUsuario,
            @RequestBody M2mRoleSyncRequestDTO request
    );
}
