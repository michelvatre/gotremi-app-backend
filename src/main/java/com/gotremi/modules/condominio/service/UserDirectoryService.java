package com.gotremi.modules.condominio.service;

import com.gotremi.core.client.dto.UserSummaryDTO;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

public interface UserDirectoryService {

    UserSummaryDTO obtenerUsuarioPorId(UUID userId);

    Map<UUID, UserSummaryDTO> obtenerUsuariosPorLote(Set<UUID> userIds);
}
