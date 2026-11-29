package com.gotremi.modules.condominio.service;

import com.gotremi.core.client.AuthUserLookupClient;
import com.gotremi.core.client.dto.UserBatchLookupRequestDTO;
import com.gotremi.core.client.dto.UserSummaryDTO;
import com.gotremi.core.response.ApiResponse;
import com.gotremi.modules.condominio.service.impl.UserDirectoryServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserDirectoryServiceTest {

    @Mock
    private AuthUserLookupClient authClient;

    @InjectMocks
    private UserDirectoryServiceImpl userDirectoryService;

    private static final UUID USER_ID_1 = UUID.fromString("ead93ba6-f15f-47f3-9ae9-650206d1127d");
    private static final UUID USER_ID_2 = UUID.fromString("8f4c71b2-293e-4d91-92b1-8c4d2e5a1092");

    @Test
    @DisplayName("Debe consultar usuario individual exitosamente")
    void obtenerUsuarioPorId_Exitoso() {
        UserSummaryDTO expected = new UserSummaryDTO(
                USER_ID_1,
                "juan.perez",
                "juan.perez@mitre.com",
                "Juan",
                "Pérez González",
                "Juan Pérez González",
                "+52 55 1234 5678",
                "https://storage.mitre.com/avatars/juan.png",
                true
        );

        when(authClient.obtenerResumenPorId(USER_ID_1)).thenReturn(ApiResponse.success(expected));

        UserSummaryDTO actual = userDirectoryService.obtenerUsuarioPorId(USER_ID_1);

        assertThat(actual).isNotNull();
        assertThat(actual.id()).isEqualTo(USER_ID_1);
        assertThat(actual.username()).isEqualTo("juan.perez");
        assertThat(actual.email()).isEqualTo("juan.perez@mitre.com");
        assertThat(actual.telefono()).isEqualTo("+52 55 1234 5678");
        assertThat(actual.nombreCompleto()).isEqualTo("Juan Pérez González");
    }

    @Test
    @DisplayName("Debe retornar fallback seguro cuando falla el Auth Server en consulta individual")
    void obtenerUsuarioPorId_FallbackAnteError() {
        when(authClient.obtenerResumenPorId(USER_ID_1)).thenThrow(new RuntimeException("Connection timed out"));

        UserSummaryDTO actual = userDirectoryService.obtenerUsuarioPorId(USER_ID_1);

        assertThat(actual).isNotNull();
        assertThat(actual.id()).isEqualTo(USER_ID_1);
        assertThat(actual.nombreCompleto()).isEqualTo("Usuario No Disponible");
        assertThat(actual.activo()).isFalse();
    }

    @Test
    @DisplayName("Debe consultar usuarios por lote (Batch) exitosamente")
    void obtenerUsuariosPorLote_Exitoso() {
        UserSummaryDTO u1 = new UserSummaryDTO(
                USER_ID_1,
                "juan.perez",
                "juan.perez@mitre.com",
                "Juan",
                "Pérez González",
                "Juan Pérez González",
                "+52 55 1234 5678",
                "https://storage.mitre.com/avatars/juan.png",
                true
        );

        UserSummaryDTO u2 = new UserSummaryDTO(
                USER_ID_2,
                "maria.lopez",
                "maria.lopez@mitre.com",
                "María",
                "López",
                "María López",
                null,
                null,
                true
        );

        when(authClient.obtenerResumenesPorLote(any(UserBatchLookupRequestDTO.class)))
                .thenReturn(ApiResponse.success(List.of(u1, u2)));

        Map<UUID, UserSummaryDTO> resultado = userDirectoryService.obtenerUsuariosPorLote(Set.of(USER_ID_1, USER_ID_2));

        assertThat(resultado).hasSize(2);
        assertThat(resultado.get(USER_ID_1)).isEqualTo(u1);
        assertThat(resultado.get(USER_ID_2)).isEqualTo(u2);
    }

    @Test
    @DisplayName("Debe retornar mapa vacío si el set de IDs es nulo o vacío")
    void obtenerUsuariosPorLote_Vacio() {
        Map<UUID, UserSummaryDTO> r1 = userDirectoryService.obtenerUsuariosPorLote(null);
        Map<UUID, UserSummaryDTO> r2 = userDirectoryService.obtenerUsuariosPorLote(Set.of());

        assertThat(r1).isEmpty();
        assertThat(r2).isEmpty();
    }

    @Test
    @DisplayName("Debe aplicar fallback a los IDs faltantes ante error en batch")
    void obtenerUsuariosPorLote_FallbackAnteError() {
        when(authClient.obtenerResumenesPorLote(any(UserBatchLookupRequestDTO.class)))
                .thenThrow(new RuntimeException("503 Service Unavailable"));

        Map<UUID, UserSummaryDTO> resultado = userDirectoryService.obtenerUsuariosPorLote(Set.of(USER_ID_1, USER_ID_2));

        assertThat(resultado).hasSize(2);
        assertThat(resultado.get(USER_ID_1).nombreCompleto()).isEqualTo("Usuario No Disponible");
        assertThat(resultado.get(USER_ID_2).nombreCompleto()).isEqualTo("Usuario No Disponible");
    }
}
