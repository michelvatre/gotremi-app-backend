package com.gotremi.modules.condominio.service.impl;

import com.gotremi.core.client.AuthUserLookupClient;
import com.gotremi.core.client.dto.UserBatchLookupRequestDTO;
import com.gotremi.core.client.dto.UserSummaryDTO;
import com.gotremi.core.response.ApiResponse;
import com.gotremi.modules.condominio.service.UserDirectoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserDirectoryServiceImpl implements UserDirectoryService {

    private static final int BATCH_CHUNK_SIZE = 100;
    private final AuthUserLookupClient authClient;

    @Override
    public UserSummaryDTO obtenerUsuarioPorId(UUID userId) {
        if (userId == null) {
            return null;
        }

        log.debug("Paso 1/2 - Consultando resumen de usuario individual M2M. userId={}", userId);
        try {
            ApiResponse<UserSummaryDTO> response = authClient.obtenerResumenPorId(userId);
            if (response != null && response.getData() != null) {
                log.info("Paso 2/2 - Resumen de usuario obtenido exitosamente. userId={}", userId);
                return response.getData();
            }
        } catch (Exception e) {
            log.warn("Paso 2/2 - No fue posible obtener datos del usuario {} desde el Auth Server ({}). Aplicando fallback seguro.",
                    userId, e.getMessage());
        }

        return UserSummaryDTO.fallback(userId);
    }

    @Override
    public Map<UUID, UserSummaryDTO> obtenerUsuariosPorLote(Set<UUID> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyMap();
        }

        Set<UUID> idsFiltrados = userIds.stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (idsFiltrados.isEmpty()) {
            return Collections.emptyMap();
        }

        log.debug("Paso 1/2 - Iniciando consulta de usuarios en lote (M2M). totalIds={}", idsFiltrados.size());
        Map<UUID, UserSummaryDTO> resultado = new HashMap<>();
        List<UUID> listaIds = new ArrayList<>(idsFiltrados);

        for (int i = 0; i < listaIds.size(); i += BATCH_CHUNK_SIZE) {
            int fin = Math.min(i + BATCH_CHUNK_SIZE, listaIds.size());
            Set<UUID> chunk = new HashSet<>(listaIds.subList(i, fin));

            try {
                ApiResponse<List<UserSummaryDTO>> response = authClient.obtenerResumenesPorLote(new UserBatchLookupRequestDTO(chunk));
                if (response != null && response.getData() != null) {
                    Map<UUID, UserSummaryDTO> chunkMap = response.getData().stream()
                            .filter(u -> u != null && u.id() != null)
                            .collect(Collectors.toMap(UserSummaryDTO::id, Function.identity(), (a, b) -> a));
                    resultado.putAll(chunkMap);
                }
            } catch (Exception e) {
                log.warn("Paso 2/2 - Error al procesar chunk batch de usuarios [{} a {}]: {}. Se aplicará fallback.",
                        i, fin, e.getMessage());
            }
        }

        // Asegurar que ningún ID quede nulo inyectando fallback a los faltantes
        for (UUID id : idsFiltrados) {
            resultado.putIfAbsent(id, UserSummaryDTO.fallback(id));
        }

        log.info("Paso 2/2 - Consulta batch de usuarios finalizada. procesados={}/{}", resultado.size(), idsFiltrados.size());
        return resultado;
    }
}
