package com.gotremi.modules.condominio.service;

import com.gotremi.core.client.dto.M2mRoleSyncResponseDTO;

import java.util.UUID;

public interface RoleSyncService {

    /**
     * Promueve automáticamente al usuario al rol PROPIETARIO en oauth2-ms dentro del tenant dado.
     * No revoca sesiones activas para permitir renovación silenciosa desde el Frontend.
     */
    M2mRoleSyncResponseDTO sincronizarPromocionPropietario(String tenantId, UUID usuarioId, String motivo);

    /**
     * Degrada al usuario retirando el rol PROPIETARIO en oauth2-ms cuando ya no posee casas activas
     * como propietario en el tenant. Fuerza revocación de sesión en oauth2-ms.
     */
    M2mRoleSyncResponseDTO sincronizarDegradacionPropietario(String tenantId, UUID usuarioId, String motivo);
}
