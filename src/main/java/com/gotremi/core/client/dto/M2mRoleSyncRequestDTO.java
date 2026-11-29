package com.gotremi.core.client.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record M2mRoleSyncRequestDTO(
        M2mRoleSyncAction action,
        String roleIdentifier,
        String fallbackRoleIdentifier,
        Boolean replaceDefaultRole,
        Boolean revokeSession,
        String motivo
) {
}
