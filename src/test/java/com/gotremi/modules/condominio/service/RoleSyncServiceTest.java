package com.gotremi.modules.condominio.service;

import com.gotremi.core.client.AuthM2mRoleSyncClient;
import com.gotremi.core.client.M2mTokenProvider;
import com.gotremi.core.client.dto.M2mRoleSyncAction;
import com.gotremi.core.client.dto.M2mRoleSyncRequestDTO;
import com.gotremi.core.client.dto.M2mRoleSyncResponseDTO;
import com.gotremi.core.config.M2mOAuth2Properties;
import com.gotremi.core.response.ApiResponse;
import com.gotremi.modules.condominio.service.impl.RoleSyncServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoleSyncServiceTest {

    @Mock
    private AuthM2mRoleSyncClient authM2mRoleSyncClient;

    @Mock
    private M2mTokenProvider m2mTokenProvider;

    private M2mOAuth2Properties m2mProperties;
    private RoleSyncServiceImpl roleSyncService;

    private static final String TENANT_ID = "app_mTa42IY_Uucj0Pj8tm-H05";
    private static final UUID USUARIO_ID = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        m2mProperties = new M2mOAuth2Properties();
        m2mProperties.setEnabled(true);
        m2mProperties.setClientId("ms-gotremi-m2m");
        m2mProperties.setClientSecret("super-secret-value");
        m2mProperties.setPropietarioRoleIdentifier("PROPIETARIO");
        m2mProperties.setMaxRetries(2);
        m2mProperties.setRetryBackoffMs(10L);

        roleSyncService = new RoleSyncServiceImpl(authM2mRoleSyncClient, m2mTokenProvider, m2mProperties);
    }

    @Test
    @DisplayName("Debe invocar PROMOTE a PROPIETARIO sin revocar sesión")
    void sincronizarPromocionPropietario_Exitoso() {
        M2mRoleSyncResponseDTO data = new M2mRoleSyncResponseDTO(
                UUID.randomUUID(), TENANT_ID, USUARIO_ID, "PROMOTE", "PROPIETARIO",
                true, false, 0, List.of("PROPIETARIO")
        );
        when(authM2mRoleSyncClient.sincronizarRol(eq(TENANT_ID), eq(USUARIO_ID), any()))
                .thenReturn(ApiResponse.success(data));

        M2mRoleSyncResponseDTO result = roleSyncService.sincronizarPromocionPropietario(
                TENANT_ID, USUARIO_ID, "VINCULACION_PROPIETARIO_APROBADA"
        );

        assertThat(result).isNotNull();
        assertThat(result.changed()).isTrue();
        assertThat(result.sessionRevoked()).isFalse();
        assertThat(result.currentRoles()).containsExactly("PROPIETARIO");

        ArgumentCaptor<M2mRoleSyncRequestDTO> captor = ArgumentCaptor.forClass(M2mRoleSyncRequestDTO.class);
        verify(authM2mRoleSyncClient).sincronizarRol(eq(TENANT_ID), eq(USUARIO_ID), captor.capture());
        assertThat(captor.getValue().action()).isEqualTo(M2mRoleSyncAction.PROMOTE);
        assertThat(captor.getValue().roleIdentifier()).isEqualTo("PROPIETARIO");
        assertThat(captor.getValue().replaceDefaultRole()).isTrue();
        assertThat(captor.getValue().revokeSession()).isFalse();
    }

    @Test
    @DisplayName("Debe invocar DEMOTE a PROPIETARIO forzando revocación de sesión")
    void sincronizarDegradacionPropietario_Exitoso() {
        M2mRoleSyncResponseDTO data = new M2mRoleSyncResponseDTO(
                UUID.randomUUID(), TENANT_ID, USUARIO_ID, "DEMOTE", "PROPIETARIO",
                true, true, 1, List.of("RESIDENTE")
        );
        when(authM2mRoleSyncClient.sincronizarRol(eq(TENANT_ID), eq(USUARIO_ID), any()))
                .thenReturn(ApiResponse.success(data));

        M2mRoleSyncResponseDTO result = roleSyncService.sincronizarDegradacionPropietario(
                TENANT_ID, USUARIO_ID, "ULTIMA_CASA_PROPIETARIO_DESVINCULADA"
        );

        assertThat(result).isNotNull();
        assertThat(result.changed()).isTrue();
        assertThat(result.sessionRevoked()).isTrue();
        assertThat(result.currentRoles()).containsExactly("RESIDENTE");

        ArgumentCaptor<M2mRoleSyncRequestDTO> captor = ArgumentCaptor.forClass(M2mRoleSyncRequestDTO.class);
        verify(authM2mRoleSyncClient).sincronizarRol(eq(TENANT_ID), eq(USUARIO_ID), captor.capture());
        assertThat(captor.getValue().action()).isEqualTo(M2mRoleSyncAction.DEMOTE);
        assertThat(captor.getValue().revokeSession()).isTrue();
    }

    @Test
    @DisplayName("Debe omitir llamada M2M y retornar noOp si las credenciales no están configuradas")
    void sincronizar_SinCredenciales_RetornaNoOp() {
        m2mProperties.setClientSecret("");

        M2mRoleSyncResponseDTO result = roleSyncService.sincronizarPromocionPropietario(
                TENANT_ID, USUARIO_ID, "VINCULACION_PROPIETARIO_APROBADA"
        );

        assertThat(result.changed()).isFalse();
        verifyNoInteractions(authM2mRoleSyncClient);
    }

    @Test
    @DisplayName("Debe invalidar caché del token M2M y reintentar una vez ante 401 Unauthorized")
    void sincronizar_Error401_InvalidaTokenYReintenta() {
        M2mRoleSyncResponseDTO data = new M2mRoleSyncResponseDTO(
                UUID.randomUUID(), TENANT_ID, USUARIO_ID, "PROMOTE", "PROPIETARIO",
                true, false, 0, List.of("PROPIETARIO")
        );
        HttpClientErrorException unauthorized = HttpClientErrorException.create(
                HttpStatus.UNAUTHORIZED, "Unauthorized", HttpHeaders.EMPTY, new byte[0], StandardCharsets.UTF_8
        );

        when(authM2mRoleSyncClient.sincronizarRol(eq(TENANT_ID), eq(USUARIO_ID), any()))
                .thenThrow(unauthorized)
                .thenReturn(ApiResponse.success(data));

        M2mRoleSyncResponseDTO result = roleSyncService.sincronizarPromocionPropietario(
                TENANT_ID, USUARIO_ID, "VINCULACION_PROPIETARIO_APROBADA"
        );

        assertThat(result.changed()).isTrue();
        verify(m2mTokenProvider, times(1)).invalidateToken();
        verify(authM2mRoleSyncClient, times(2)).sincronizarRol(eq(TENANT_ID), eq(USUARIO_ID), any());
    }

    @Test
    @DisplayName("Debe reintentar ante error transitorio 5xx de oauth2-ms")
    void sincronizar_Error5xx_ReintentaConBackoff() {
        M2mRoleSyncResponseDTO data = new M2mRoleSyncResponseDTO(
                UUID.randomUUID(), TENANT_ID, USUARIO_ID, "PROMOTE", "PROPIETARIO",
                true, false, 0, List.of("PROPIETARIO")
        );
        HttpServerErrorException serverError = HttpServerErrorException.create(
                HttpStatus.SERVICE_UNAVAILABLE, "Service Unavailable", HttpHeaders.EMPTY, new byte[0], StandardCharsets.UTF_8
        );

        when(authM2mRoleSyncClient.sincronizarRol(eq(TENANT_ID), eq(USUARIO_ID), any()))
                .thenThrow(serverError)
                .thenReturn(ApiResponse.success(data));

        M2mRoleSyncResponseDTO result = roleSyncService.sincronizarPromocionPropietario(
                TENANT_ID, USUARIO_ID, "VINCULACION_PROPIETARIO_APROBADA"
        );

        assertThat(result.changed()).isTrue();
        verify(authM2mRoleSyncClient, times(2)).sincronizarRol(eq(TENANT_ID), eq(USUARIO_ID), any());
    }

    @Test
    @DisplayName("Debe manejar 403 Forbidden (ej. SUPER_ADMIN protegido) sin lanzar excepción")
    void sincronizar_Error403_RetornaNoOpSinExcepcion() {
        HttpClientErrorException forbidden = HttpClientErrorException.create(
                HttpStatus.FORBIDDEN, "Forbidden", HttpHeaders.EMPTY,
                "{\"codError\":\"M2M-OPE-004\"}".getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8
        );

        when(authM2mRoleSyncClient.sincronizarRol(eq(TENANT_ID), eq(USUARIO_ID), any()))
                .thenThrow(forbidden);

        M2mRoleSyncResponseDTO result = roleSyncService.sincronizarPromocionPropietario(
                TENANT_ID, USUARIO_ID, "VINCULACION_PROPIETARIO_APROBADA"
        );

        assertThat(result.changed()).isFalse();
        verify(authM2mRoleSyncClient, times(1)).sincronizarRol(eq(TENANT_ID), eq(USUARIO_ID), any());
    }
}
