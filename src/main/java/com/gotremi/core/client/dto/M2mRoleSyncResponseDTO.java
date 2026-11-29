package com.gotremi.core.client.dto;

import java.util.List;
import java.util.UUID;

public record M2mRoleSyncResponseDTO(
        UUID idApp,
        String clientId,
        UUID idUsuario,
        String action,
        String syncedRole,
        Boolean changed,
        Boolean sessionRevoked,
        Integer revokedSessionsCount,
        List<String> currentRoles
) {
    public static M2mRoleSyncResponseDTO noOp(String action, String role) {
        return new M2mRoleSyncResponseDTO(
                null,
                null,
                null,
                action,
                role,
                false,
                false,
                0,
                List.of()
        );
    }
}
