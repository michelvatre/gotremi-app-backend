package com.gotremi.modules.condominio.service.impl;

import com.gotremi.core.client.AuthM2mRoleSyncClient;
import com.gotremi.core.client.M2mTokenProvider;
import com.gotremi.core.client.dto.M2mRoleSyncAction;
import com.gotremi.core.client.dto.M2mRoleSyncRequestDTO;
import com.gotremi.core.client.dto.M2mRoleSyncResponseDTO;
import com.gotremi.core.config.M2mOAuth2Properties;
import com.gotremi.core.response.ApiResponse;
import com.gotremi.modules.condominio.service.RoleSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RoleSyncServiceImpl implements RoleSyncService {

    private final AuthM2mRoleSyncClient authM2mRoleSyncClient;
    private final M2mTokenProvider m2mTokenProvider;
    private final M2mOAuth2Properties m2mProperties;

    @Override
    public M2mRoleSyncResponseDTO sincronizarPromocionPropietario(String tenantId, UUID usuarioId, String motivo) {
        String roleCode = m2mProperties.getPropietarioRoleIdentifier();
        M2mRoleSyncRequestDTO request = new M2mRoleSyncRequestDTO(
                M2mRoleSyncAction.PROMOTE,
                roleCode,
                null,
                true,
                false,
                motivo
        );
        return ejecutarSincronizacionConResiliencia(tenantId, usuarioId, request);
    }

    @Override
    public M2mRoleSyncResponseDTO sincronizarDegradacionPropietario(String tenantId, UUID usuarioId, String motivo) {
        String roleCode = m2mProperties.getPropietarioRoleIdentifier();
        M2mRoleSyncRequestDTO request = new M2mRoleSyncRequestDTO(
                M2mRoleSyncAction.DEMOTE,
                roleCode,
                null,
                null,
                true,
                motivo
        );
        return ejecutarSincronizacionConResiliencia(tenantId, usuarioId, request);
    }

    private M2mRoleSyncResponseDTO ejecutarSincronizacionConResiliencia(
            String tenantId,
            UUID usuarioId,
            M2mRoleSyncRequestDTO request
    ) {
        String actionName = request.action().name();
        String roleCode = request.roleIdentifier();

        log.debug("Paso 1/3 - Validando precondiciones para sincronización M2M de rol. tenantId={}, usuarioId={}, action={}, role={}",
                tenantId, usuarioId, actionName, roleCode);

        if (tenantId == null || tenantId.isBlank() || usuarioId == null) {
            log.warn("Sincronización M2M omitida: tenantId o usuarioId inválido.");
            return M2mRoleSyncResponseDTO.noOp(actionName, roleCode);
        }

        if (!m2mProperties.isConfigured()) {
            log.warn("Sincronización M2M ({}) omitida: credenciales M2M (app.services.m2m.client-id/secret) no configuradas o módulo deshabilitado.",
                    actionName);
            return M2mRoleSyncResponseDTO.noOp(actionName, roleCode);
        }

        int maxAttempts = Math.max(1, m2mProperties.getMaxRetries() + 1);
        boolean tokenInvalidatedOnce = false;

        log.debug("Paso 2/3 - Invocando endpoint M2M en oauth2-ms (maxAttempts={}).", maxAttempts);
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                ApiResponse<M2mRoleSyncResponseDTO> apiResponse = authM2mRoleSyncClient.sincronizarRol(
                        tenantId.trim(),
                        usuarioId,
                        request
                );
                M2mRoleSyncResponseDTO data = (apiResponse != null && apiResponse.getData() != null)
                        ? apiResponse.getData()
                        : M2mRoleSyncResponseDTO.noOp(actionName, roleCode);

                log.info("Paso 3/3 - Sincronización M2M completada. tenantId={}, usuarioId={}, action={}, changed={}, sessionRevoked={}, currentRoles={}",
                        tenantId, usuarioId, actionName, data.changed(), data.sessionRevoked(), data.currentRoles());
                return data;

            } catch (HttpClientErrorException.Unauthorized e) {
                log.warn("Token M2M rechazado con 401 en intento {}/{}. Invalidando caché de token.", attempt, maxAttempts);
                if (!tokenInvalidatedOnce) {
                    m2mTokenProvider.invalidateToken();
                    tokenInvalidatedOnce = true;
                    continue;
                }
                log.error("Fallo definitivo de autenticación M2M (401) al sincronizar rol para usuario {}: {}",
                        usuarioId, e.getMessage());
                return M2mRoleSyncResponseDTO.noOp(actionName, roleCode);

            } catch (HttpClientErrorException.Forbidden e) {
                // Caso esperado si el usuario es SUPER_ADMIN (M2M-OPE-004) o involucra roles administrativos (M2M-OPE-003)
                log.warn("Paso 3/3 - Sincronización M2M protegida/omitida por oauth2-ms (403 Forbidden). tenantId={}, usuarioId={}, action={}, detalle={}",
                        tenantId, usuarioId, actionName, e.getResponseBodyAsString());
                return M2mRoleSyncResponseDTO.noOp(actionName, roleCode);

            } catch (HttpClientErrorException e) {
                log.warn("Paso 3/3 - Error funcional del cliente en oauth2-ms ({}) durante {}: {}",
                        e.getStatusCode(), actionName, e.getResponseBodyAsString());
                return M2mRoleSyncResponseDTO.noOp(actionName, roleCode);

            } catch (HttpServerErrorException | ResourceAccessException e) {
                log.warn("Error transitorio en comunicación M2M con oauth2-ms (intento {}/{}): {}",
                        attempt, maxAttempts, e.getMessage());
                if (attempt < maxAttempts) {
                    esperarBackoff(m2mProperties.getRetryBackoffMs() * attempt);
                } else {
                    log.error("Agotados los {} intentos de sincronización M2M ({}) para usuario {} en tenant {}. Se conserva el cambio local en ms-gotremi.",
                            maxAttempts, actionName, usuarioId, tenantId);
                }
            } catch (Exception e) {
                log.error("Error inesperado en sincronización M2M ({}) para usuario {}: {}",
                        actionName, usuarioId, e.getMessage(), e);
                return M2mRoleSyncResponseDTO.noOp(actionName, roleCode);
            }
        }

        return M2mRoleSyncResponseDTO.noOp(actionName, roleCode);
    }

    private void esperarBackoff(long delayMs) {
        if (delayMs <= 0) {
            return;
        }
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }
}
