package com.gotremi.modules.condominio.service;

import com.gotremi.core.client.dto.M2mRoleSyncResponseDTO;
import com.gotremi.core.notification.dto.NotificationRequestDTO;
import com.gotremi.core.notification.service.NotificationService;
import com.gotremi.core.storage.dto.FileDownloadDTO;
import com.gotremi.core.storage.service.FileStorageService;
import com.gotremi.modules.condominio.dto.AprobacionResidenteRequestDTO;
import com.gotremi.modules.condominio.enums.CodigoEventoNotificacion;
import com.gotremi.modules.condominio.dto.SolicitudResidenteRequestDTO;
import com.gotremi.modules.condominio.dto.UsuarioCasaActualizacionRequestDTO;
import com.gotremi.modules.condominio.dto.UsuarioCasaResponseDTO;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.UsuarioCasaEntity;
import com.gotremi.modules.condominio.enums.EstatusAprobacion;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.TipoRelacionUsuario;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.UsuarioCasaRepository;
import com.gotremi.modules.condominio.service.impl.ResidenteWorkflowServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResidenteWorkflowServiceTest {

        @Mock
        private UsuarioCasaRepository usuarioCasaRepository;

        @Mock
        private CasaRepository casaRepository;

        @Mock
        private CargoCasaRepository cargoCasaRepository;

        @Mock
        private NotificationService notificationService;

        @Mock
        private UserDirectoryService userDirectoryService;

        @Mock
        private FileStorageService fileStorageService;

        @Mock
        private RoleSyncService roleSyncService;

        @InjectMocks
        private ResidenteWorkflowServiceImpl residenteWorkflowService;

        private static final String TENANT_ID = "tenant-condominio-1";
        private static final UUID USUARIO_SOLICITANTE = UUID.randomUUID();
        private static final UUID CASA_ID = UUID.randomUUID();

        @Test
        @DisplayName("Debe solicitar vinculación exitosamente y quedar en estatus PENDIENTE")
        void solicitarVinculacion_Exitoso() {
                SolicitudResidenteRequestDTO request = new SolicitudResidenteRequestDTO(
                                CASA_ID,
                                TipoRelacionUsuario.PROPIETARIO,
                                true,
                                "https://r2.dev/escritura.pdf");

                CasaEntity casa = CasaEntity.builder()
                                .id(CASA_ID)
                                .tenantId(TENANT_ID)
                                .numeroIdentificador("Casa 21")
                                .estatus(EstatusCasa.ACTIVA)
                                .build();

                when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
                when(usuarioCasaRepository.findByTenantIdAndUsuarioIdAndCasaId(TENANT_ID, USUARIO_SOLICITANTE, CASA_ID))
                                .thenReturn(Optional.empty());
                when(usuarioCasaRepository.findPropietarioPrincipalActivo(any(), any(), any()))
                                .thenReturn(Optional.empty());

                UsuarioCasaEntity saved = UsuarioCasaEntity.builder()
                                .id(UUID.randomUUID())
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .tipoRelacion(TipoRelacionUsuario.PROPIETARIO)
                                .esPropietarioPrincipal(true)
                                .estatusAprobacion(EstatusAprobacion.PENDIENTE)
                                .createdAt(OffsetDateTime.now())
                                .build();

                when(usuarioCasaRepository.save(any(UsuarioCasaEntity.class))).thenReturn(saved);

                UsuarioCasaResponseDTO response = residenteWorkflowService.solicitarVinculacion(request, TENANT_ID,
                                USUARIO_SOLICITANTE);

                assertThat(response).isNotNull();
                assertThat(response.estatusAprobacion()).isEqualTo(EstatusAprobacion.PENDIENTE);
                assertThat(response.esPropietarioPrincipal()).isTrue();
                verify(usuarioCasaRepository).save(any(UsuarioCasaEntity.class));
        }

        @Test
        @DisplayName("Debe permitir re-solicitar vinculación si la anterior fue rechazada")
        void solicitarVinculacion_PreviamenteRechazada_ActualizaAPendiente() {
                SolicitudResidenteRequestDTO request = new SolicitudResidenteRequestDTO(
                                CASA_ID,
                                TipoRelacionUsuario.FAMILIAR,
                                false,
                                null);

                CasaEntity casa = CasaEntity.builder()
                                .id(CASA_ID)
                                .tenantId(TENANT_ID)
                                .numeroIdentificador("Casa 21")
                                .estatus(EstatusCasa.ACTIVA)
                                .build();

                OffsetDateTime fechaSolicitudAntigua = OffsetDateTime.now().minusDays(45);
                UsuarioCasaEntity existenteRechazado = UsuarioCasaEntity.builder()
                                .id(UUID.randomUUID())
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .tipoRelacion(TipoRelacionUsuario.INQUILINO)
                                .esPropietarioPrincipal(false)
                                .estatusAprobacion(EstatusAprobacion.RECHAZADO)
                                .motivoRechazo("Falta de comprobante")
                                .createdAt(fechaSolicitudAntigua)
                                .build();

                when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
                when(usuarioCasaRepository.findByTenantIdAndUsuarioIdAndCasaId(TENANT_ID, USUARIO_SOLICITANTE, CASA_ID))
                                .thenReturn(Optional.of(existenteRechazado));
                when(usuarioCasaRepository.findPropietarioPrincipalActivo(any(), any(), any()))
                                .thenReturn(Optional.empty());

                when(usuarioCasaRepository.save(any(UsuarioCasaEntity.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                UsuarioCasaResponseDTO response = residenteWorkflowService.solicitarVinculacion(request, TENANT_ID,
                                USUARIO_SOLICITANTE);

                assertThat(response).isNotNull();
                assertThat(response.estatusAprobacion()).isEqualTo(EstatusAprobacion.PENDIENTE);
                assertThat(existenteRechazado.getEstatusAprobacion()).isEqualTo(EstatusAprobacion.PENDIENTE);
                assertThat(existenteRechazado.getMotivoRechazo()).isNull();
                assertThat(existenteRechazado.getCreatedAt()).isAfter(fechaSolicitudAntigua);
                verify(usuarioCasaRepository).save(existenteRechazado);
        }

        @Test
        @DisplayName("Debe lanzar COND-VINC-005 si el usuario ya tiene una vinculación activa para la casa")
        void solicitarVinculacion_Duplicada_LanzaExcepcion() {
                SolicitudResidenteRequestDTO request = new SolicitudResidenteRequestDTO(
                                CASA_ID,
                                TipoRelacionUsuario.INQUILINO,
                                false,
                                null);

                CasaEntity casa = CasaEntity.builder()
                                .id(CASA_ID)
                                .tenantId(TENANT_ID)
                                .numeroIdentificador("Casa 21")
                                .estatus(EstatusCasa.ACTIVA)
                                .build();

                UsuarioCasaEntity existentePendiente = UsuarioCasaEntity.builder()
                                .id(UUID.randomUUID())
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .estatusAprobacion(EstatusAprobacion.PENDIENTE)
                                .build();

                when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(casa));
                when(usuarioCasaRepository.findByTenantIdAndUsuarioIdAndCasaId(TENANT_ID, USUARIO_SOLICITANTE, CASA_ID))
                                .thenReturn(Optional.of(existentePendiente));

                assertThatThrownBy(() -> residenteWorkflowService.solicitarVinculacion(request, TENANT_ID,
                                USUARIO_SOLICITANTE))
                                .isInstanceOf(CondominioException.class)
                                .satisfies(ex -> {
                                        CondominioException ce = (CondominioException) ex;
                                        assertThat(ce.getCodError()).isEqualTo(
                                                        CondominioErrorCode.ERR_VINC_SOLICITUD_DUPLICADA.getCodError());
                                });
        }

        @Test
        @DisplayName("Debe resolver solicitud con aprobación y asignar estatus APROBADO_ADMIN")
        void resolverSolicitud_AprobadaPorAdmin() {
                UUID solicitudId = UUID.randomUUID();
                UUID adminId = UUID.randomUUID();

                CasaEntity casa = CasaEntity.builder()
                                .id(CASA_ID)
                                .numeroIdentificador("Casa 21")
                                .build();

                UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                                .id(solicitudId)
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .tipoRelacion(TipoRelacionUsuario.INQUILINO)
                                .esPropietarioPrincipal(false)
                                .estatusAprobacion(EstatusAprobacion.PENDIENTE)
                                .build();

                when(usuarioCasaRepository.findByTenantIdAndId(TENANT_ID, solicitudId))
                                .thenReturn(Optional.of(vinculacion));
                when(usuarioCasaRepository.save(any(UsuarioCasaEntity.class)))
                                .thenAnswer(inv -> inv.getArgument(0));

                AprobacionResidenteRequestDTO aprobacion = new AprobacionResidenteRequestDTO(true, null);
                UsuarioCasaResponseDTO response = residenteWorkflowService.resolverSolicitud(
                                solicitudId, aprobacion, TENANT_ID, adminId, true);

                assertThat(response).isNotNull();
                assertThat(response.estatusAprobacion()).isEqualTo(EstatusAprobacion.APROBADO_ADMIN);
                assertThat(response.aprobadoPorUsuarioId()).isEqualTo(adminId);
        }

        @Test
        @DisplayName("Debe consultar detalle de solicitud por ID")
        void testObtenerSolicitudPorId() {
                UUID solicitudId = UUID.randomUUID();
                CasaEntity casa = CasaEntity.builder().id(CASA_ID).numeroIdentificador("Casa 21").build();
                UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                                .id(solicitudId)
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .tipoRelacion(TipoRelacionUsuario.PROPIETARIO)
                                .estatusAprobacion(EstatusAprobacion.PENDIENTE)
                                .build();

                when(usuarioCasaRepository.findByTenantIdAndId(TENANT_ID, solicitudId))
                                .thenReturn(Optional.of(vinculacion));

                UsuarioCasaResponseDTO response = residenteWorkflowService.obtenerSolicitudPorId(solicitudId,
                                TENANT_ID);

                assertThat(response).isNotNull();
                assertThat(response.id()).isEqualTo(solicitudId);
                assertThat(response.numeroCasa()).isEqualTo("Casa 21");
        }

        @Test
        @DisplayName("Debe permitir al usuario solicitante cancelar su propia solicitud pendiente")
        void testCancelarSolicitudPorUsuario() {
                UUID solicitudId = UUID.randomUUID();
                CasaEntity casa = CasaEntity.builder().id(CASA_ID).numeroIdentificador("Casa 21").build();
                UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                                .id(solicitudId)
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .estatusAprobacion(EstatusAprobacion.PENDIENTE)
                                .build();

                when(usuarioCasaRepository.findByTenantIdAndId(TENANT_ID, solicitudId))
                                .thenReturn(Optional.of(vinculacion));
                when(usuarioCasaRepository.save(any(UsuarioCasaEntity.class))).thenAnswer(i -> i.getArgument(0));

                UsuarioCasaResponseDTO response = residenteWorkflowService.cancelarSolicitud(
                                solicitudId, TENANT_ID, USUARIO_SOLICITANTE, false);

                assertThat(response).isNotNull();
                assertThat(response.estatusAprobacion()).isEqualTo(EstatusAprobacion.RECHAZADO);
                assertThat(response.motivoRechazo()).contains("cancelada voluntariamente");
        }

        @Test
        @DisplayName("Debe actualizar datos de vinculación de habitante exitosamente")
        void testActualizarVinculacion() {
                UUID vinculacionId = UUID.randomUUID();
                UUID adminId = UUID.randomUUID();
                CasaEntity casa = CasaEntity.builder().id(CASA_ID).numeroIdentificador("Casa 21").build();
                UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                                .id(vinculacionId)
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .tipoRelacion(TipoRelacionUsuario.INQUILINO)
                                .esPropietarioPrincipal(false)
                                .estatusAprobacion(EstatusAprobacion.APROBADO_ADMIN)
                                .build();

                when(usuarioCasaRepository.findByTenantIdAndId(TENANT_ID, vinculacionId))
                                .thenReturn(Optional.of(vinculacion));
                when(usuarioCasaRepository.save(any(UsuarioCasaEntity.class))).thenAnswer(i -> i.getArgument(0));

                com.gotremi.modules.condominio.dto.UsuarioCasaActualizacionRequestDTO updateDTO = new com.gotremi.modules.condominio.dto.UsuarioCasaActualizacionRequestDTO(
                                TipoRelacionUsuario.COPROPIETARIO,
                                false,
                                "https://r2.gotremi.com/nuevo_contrato.pdf");

                UsuarioCasaResponseDTO response = residenteWorkflowService.actualizarVinculacion(
                                vinculacionId, updateDTO, TENANT_ID, adminId, true);

                assertThat(response).isNotNull();
                assertThat(response.tipoRelacion()).isEqualTo(TipoRelacionUsuario.COPROPIETARIO);
                assertThat(response.documentoAcreditacionUrl()).isEqualTo("https://r2.gotremi.com/nuevo_contrato.pdf");
        }

        @Test
        @DisplayName("Debe listar solicitudes pendientes enriquecidas con datos del usuario vía batch")
        void testListarSolicitudesPendientes_Enriquecido() {
                UUID solicitudId = UUID.randomUUID();
                CasaEntity casa = CasaEntity.builder().id(CASA_ID).numeroIdentificador("Casa 21").build();
                UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                                .id(solicitudId)
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .tipoRelacion(TipoRelacionUsuario.PROPIETARIO)
                                .estatusAprobacion(EstatusAprobacion.PENDIENTE)
                                .build();

                org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(0,
                                10);
                org.springframework.data.domain.Page<UsuarioCasaEntity> page = new org.springframework.data.domain.PageImpl<>(
                                java.util.List.of(vinculacion), pageable, 1);

                when(usuarioCasaRepository.findByTenantIdAndEstatusAprobacion(TENANT_ID, EstatusAprobacion.PENDIENTE,
                                pageable))
                                .thenReturn(page);

                com.gotremi.core.client.dto.UserSummaryDTO userSummary = new com.gotremi.core.client.dto.UserSummaryDTO(
                                USUARIO_SOLICITANTE,
                                "juan.perez",
                                "juan.perez@mitre.com",
                                "Juan",
                                "Pérez",
                                "Juan Pérez",
                                "+52 55 1234 5678",
                                "https://avatar.url",
                                true);

                when(userDirectoryService.obtenerUsuariosPorLote(java.util.Set.of(USUARIO_SOLICITANTE)))
                                .thenReturn(java.util.Map.of(USUARIO_SOLICITANTE, userSummary));

                org.springframework.data.domain.Page<UsuarioCasaResponseDTO> resultado = residenteWorkflowService
                                .listarSolicitudesPendientes(TENANT_ID, pageable);

                assertThat(resultado).isNotNull();
                assertThat(resultado.getContent()).hasSize(1);
                UsuarioCasaResponseDTO dto = resultado.getContent().get(0);
                assertThat(dto.usuarioId()).isEqualTo(USUARIO_SOLICITANTE);
                assertThat(dto.usuario()).isNotNull();
                assertThat(dto.usuario().nombreCompleto()).isEqualTo("Juan Pérez");
                assertThat(dto.usuario().telefono()).isEqualTo("+52 55 1234 5678");
        }

        @Test
        @DisplayName("Debe listar mis casas enriqueciendo los datos del propietario principal de la vivienda")
        void testListarMisCasas_ConPropietario() {
                UUID vinculacionId = UUID.randomUUID();
                UUID ownerUserId = UUID.randomUUID();
                CasaEntity casa = CasaEntity.builder().id(CASA_ID).numeroIdentificador("Casa 21").build();

                UsuarioCasaEntity vinculacionInquilino = UsuarioCasaEntity.builder()
                                .id(vinculacionId)
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .tipoRelacion(TipoRelacionUsuario.INQUILINO)
                                .esPropietarioPrincipal(false)
                                .estatusAprobacion(EstatusAprobacion.APROBADO_DUENO)
                                .build();

                UsuarioCasaEntity vinculacionOwner = UsuarioCasaEntity.builder()
                                .id(UUID.randomUUID())
                                .tenantId(TENANT_ID)
                                .usuarioId(ownerUserId)
                                .casa(casa)
                                .tipoRelacion(TipoRelacionUsuario.PROPIETARIO)
                                .esPropietarioPrincipal(true)
                                .estatusAprobacion(EstatusAprobacion.APROBADO_DUENO)
                                .build();

                org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(0,
                                10);
                org.springframework.data.domain.Page<UsuarioCasaEntity> page = new org.springframework.data.domain.PageImpl<>(
                                java.util.List.of(vinculacionInquilino), pageable, 1);

                when(usuarioCasaRepository.findByTenantIdAndUsuarioIdAndEstatusIn(any(), any(), any(), any()))
                                .thenReturn(page);
                when(usuarioCasaRepository.findPropietariosPrincipalesPorCasas(any(), any(), any()))
                                .thenReturn(java.util.List.of(vinculacionOwner));

                com.gotremi.core.client.dto.UserSummaryDTO ownerSummary = new com.gotremi.core.client.dto.UserSummaryDTO(
                                ownerUserId,
                                "roberto.dueno",
                                "roberto@mitre.com",
                                "Roberto",
                                "Gómez",
                                "Roberto Gómez",
                                "+52 442 555 1234",
                                null,
                                true);

                when(userDirectoryService.obtenerUsuariosPorLote(java.util.Set.of(ownerUserId)))
                                .thenReturn(java.util.Map.of(ownerUserId, ownerSummary));

                org.springframework.data.domain.Page<UsuarioCasaResponseDTO> resultado = residenteWorkflowService
                                .listarMisCasas(TENANT_ID, USUARIO_SOLICITANTE, pageable);

                assertThat(resultado).isNotNull();
                assertThat(resultado.getContent()).hasSize(1);
                UsuarioCasaResponseDTO dto = resultado.getContent().get(0);
                assertThat(dto.usuario()).isNull(); // El usuario en sesión es Juan, no es necesario duplicarlo
                assertThat(dto.propietario()).isNotNull();
                assertThat(dto.propietario().nombreCompleto()).isEqualTo("Roberto Gómez");
                assertThat(dto.propietario().telefono()).isEqualTo("+52 442 555 1234");
        }

        @Test
        @DisplayName("Debe listar mis casas con propietario null si la casa aún no tiene dueño asignado")
        void testListarMisCasas_SinPropietario() {
                UUID vinculacionId = UUID.randomUUID();
                CasaEntity casa = CasaEntity.builder().id(CASA_ID).numeroIdentificador("Casa 21").build();

                UsuarioCasaEntity vinculacionInquilino = UsuarioCasaEntity.builder()
                                .id(vinculacionId)
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .tipoRelacion(TipoRelacionUsuario.INQUILINO)
                                .esPropietarioPrincipal(false)
                                .estatusAprobacion(EstatusAprobacion.APROBADO_ADMIN)
                                .build();

                org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(0,
                                10);
                org.springframework.data.domain.Page<UsuarioCasaEntity> page = new org.springframework.data.domain.PageImpl<>(
                                java.util.List.of(vinculacionInquilino), pageable, 1);

                when(usuarioCasaRepository.findByTenantIdAndUsuarioIdAndEstatusIn(any(), any(), any(), any()))
                                .thenReturn(page);
                when(usuarioCasaRepository.findPropietariosPrincipalesPorCasas(any(), any(), any()))
                                .thenReturn(java.util.Collections.emptyList());
                when(userDirectoryService.obtenerUsuariosPorLote(java.util.Collections.emptySet()))
                                .thenReturn(java.util.Collections.emptyMap());

                org.springframework.data.domain.Page<UsuarioCasaResponseDTO> resultado = residenteWorkflowService
                                .listarMisCasas(TENANT_ID, USUARIO_SOLICITANTE, pageable);

                assertThat(resultado).isNotNull();
                assertThat(resultado.getContent()).hasSize(1);
                UsuarioCasaResponseDTO dto = resultado.getContent().get(0);
                assertThat(dto.propietario()).isNull(); // No hay dueño principal asignado
        }

        @Test
        @DisplayName("Debe marcar una casa como favorita desmarcando las anteriores")
        void testMarcarCasaFavorita_Exitoso() {
                UUID vinculacionId = UUID.randomUUID();
                CasaEntity casa = CasaEntity.builder().id(CASA_ID).numeroIdentificador("Casa 21").build();

                UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                                .id(vinculacionId)
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .tipoRelacion(TipoRelacionUsuario.PROPIETARIO)
                                .esPropietarioPrincipal(true)
                                .esFavorita(false)
                                .estatusAprobacion(EstatusAprobacion.APROBADO_ADMIN)
                                .build();

                when(usuarioCasaRepository.findByTenantIdAndId(TENANT_ID, vinculacionId))
                                .thenReturn(Optional.of(vinculacion));
                when(usuarioCasaRepository.save(any(UsuarioCasaEntity.class))).thenAnswer(i -> i.getArgument(0));

                UsuarioCasaResponseDTO response = residenteWorkflowService.marcarCasaFavorita(vinculacionId, TENANT_ID,
                                USUARIO_SOLICITANTE);

                assertThat(response).isNotNull();
                assertThat(response.esFavorita()).isTrue();
                verify(usuarioCasaRepository).desmarcarTodasFavoritasDelUsuario(TENANT_ID, USUARIO_SOLICITANTE);
                verify(usuarioCasaRepository).save(vinculacion);
        }

        @Test
        @DisplayName("Debe fallar al marcar como favorita una casa de otro usuario")
        void testMarcarCasaFavorita_NoAutorizado() {
                UUID vinculacionId = UUID.randomUUID();
                UUID otroUsuario = UUID.randomUUID();
                CasaEntity casa = CasaEntity.builder().id(CASA_ID).numeroIdentificador("Casa 21").build();

                UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                                .id(vinculacionId)
                                .tenantId(TENANT_ID)
                                .usuarioId(otroUsuario)
                                .casa(casa)
                                .estatusAprobacion(EstatusAprobacion.APROBADO_ADMIN)
                                .build();

                when(usuarioCasaRepository.findByTenantIdAndId(TENANT_ID, vinculacionId))
                                .thenReturn(Optional.of(vinculacion));

                assertThatThrownBy(() -> residenteWorkflowService.marcarCasaFavorita(vinculacionId, TENANT_ID,
                                USUARIO_SOLICITANTE))
                                .isInstanceOf(CondominioException.class)
                                .satisfies(ex -> {
                                        CondominioException ce = (CondominioException) ex;
                                        assertThat(ce.getCodError())
                                                        .isEqualTo(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED
                                                                        .getCodError());
                                });
        }

        @Test
        @DisplayName("Debe fallar al marcar como favorita una casa rechazada")
        void testMarcarCasaFavorita_Rechazada_LanzaExcepcion() {
                UUID vinculacionId = UUID.randomUUID();
                CasaEntity casa = CasaEntity.builder().id(CASA_ID).numeroIdentificador("Casa 21").build();

                UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                                .id(vinculacionId)
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .estatusAprobacion(EstatusAprobacion.RECHAZADO)
                                .build();

                when(usuarioCasaRepository.findByTenantIdAndId(TENANT_ID, vinculacionId))
                                .thenReturn(Optional.of(vinculacion));

                assertThatThrownBy(() -> residenteWorkflowService.marcarCasaFavorita(vinculacionId, TENANT_ID,
                                USUARIO_SOLICITANTE))
                                .isInstanceOf(CondominioException.class)
                                .satisfies(ex -> {
                                        CondominioException ce = (CondominioException) ex;
                                        assertThat(ce.getCodError()).isEqualTo(
                                                        CondominioErrorCode.ERR_VINC_CASA_NO_APROBADA_FAVORITA
                                                                        .getCodError());
                                });
        }

        @Test
        @DisplayName("Debe ocultar saldos (null) cuando la vinculación está PENDIENTE y mostrarlos cuando está APROBADO")
        void testOcultamientoSaldos_SegunEstatusAprobacion() {
                CasaEntity casa = CasaEntity.builder()
                                .id(CASA_ID)
                                .numeroIdentificador("Casa 21")
                                .saldoAFavor(new java.math.BigDecimal("1500.00"))
                                .totalAdeudo(new java.math.BigDecimal("500.00"))
                                .build();

                UsuarioCasaEntity vinculacionPendiente = UsuarioCasaEntity.builder()
                                .id(UUID.randomUUID())
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .tipoRelacion(TipoRelacionUsuario.INQUILINO)
                                .esPropietarioPrincipal(false)
                                .estatusAprobacion(EstatusAprobacion.PENDIENTE)
                                .build();

                UsuarioCasaResponseDTO dtoPendiente = UsuarioCasaResponseDTO.fromEntity(vinculacionPendiente);
                assertThat(dtoPendiente.saldoAFavor()).isNull();
                assertThat(dtoPendiente.totalAdeudo()).isNull();

                UsuarioCasaEntity vinculacionAprobada = UsuarioCasaEntity.builder()
                                .id(UUID.randomUUID())
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .tipoRelacion(TipoRelacionUsuario.PROPIETARIO)
                                .esPropietarioPrincipal(true)
                                .estatusAprobacion(EstatusAprobacion.APROBADO_ADMIN)
                                .build();

                UsuarioCasaResponseDTO dtoAprobado = UsuarioCasaResponseDTO.fromEntity(vinculacionAprobada);
                assertThat(dtoAprobado.saldoAFavor()).isEqualByComparingTo("1500.00");
                assertThat(dtoAprobado.totalAdeudo()).isEqualByComparingTo("500.00");
        }

        @Test
        @DisplayName("Debe despachar notificación con metadatos y código SOLICITUD_ACCESO_APROBADA")
        void testResolverSolicitud_NotificaAprobacionConMetadatos() {
                UUID solicitudId = UUID.randomUUID();
                UUID adminId = UUID.randomUUID();
                CasaEntity casa = CasaEntity.builder()
                                .id(CASA_ID)
                                .numeroIdentificador("Casa 21")
                                .build();
                UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                                .id(solicitudId)
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .tipoRelacion(TipoRelacionUsuario.INQUILINO)
                                .estatusAprobacion(EstatusAprobacion.PENDIENTE)
                                .build();

                when(usuarioCasaRepository.findByTenantIdAndId(TENANT_ID, solicitudId))
                                .thenReturn(Optional.of(vinculacion));
                when(usuarioCasaRepository.save(any(UsuarioCasaEntity.class)))
                                .thenAnswer(inv -> inv.getArgument(0));

                AprobacionResidenteRequestDTO aprobacion = new AprobacionResidenteRequestDTO(true, null);
                residenteWorkflowService.resolverSolicitud(solicitudId, aprobacion, TENANT_ID, adminId, true);

                ArgumentCaptor<NotificationRequestDTO> captor = ArgumentCaptor.forClass(NotificationRequestDTO.class);
                verify(notificationService).sendNotification(captor.capture(), eq(TENANT_ID), eq("SYSTEM"));

                NotificationRequestDTO request = captor.getValue();
                assertThat(request.getUsuarioDestinoId()).isEqualTo(USUARIO_SOLICITANTE.toString());
                assertThat(request.getMetadatos()).isNotNull();
                assertThat(request.getMetadatos().get("codigoEvento"))
                                .isEqualTo(CodigoEventoNotificacion.SOLICITUD_ACCESO_APROBADA.name());
                assertThat(request.getMetadatos().get("solicitudId")).isEqualTo(solicitudId.toString());
                assertThat(request.getMetadatos().get("casaId")).isEqualTo(CASA_ID.toString());
        }

        @Test
        @DisplayName("Debe despachar notificación con metadatos y código SOLICITUD_ACCESO_CANCELADA")
        void testCancelarSolicitud_NotificaCancelacionConMetadatos() {
                UUID solicitudId = UUID.randomUUID();
                CasaEntity casa = CasaEntity.builder()
                                .id(CASA_ID)
                                .numeroIdentificador("Casa 21")
                                .build();
                UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                                .id(solicitudId)
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .estatusAprobacion(EstatusAprobacion.PENDIENTE)
                                .build();

                when(usuarioCasaRepository.findByTenantIdAndId(TENANT_ID, solicitudId))
                                .thenReturn(Optional.of(vinculacion));
                when(usuarioCasaRepository.save(any(UsuarioCasaEntity.class))).thenAnswer(i -> i.getArgument(0));

                residenteWorkflowService.cancelarSolicitud(solicitudId, TENANT_ID, USUARIO_SOLICITANTE, false);

                ArgumentCaptor<NotificationRequestDTO> captor = ArgumentCaptor.forClass(NotificationRequestDTO.class);
                verify(notificationService).sendNotification(captor.capture(), eq(TENANT_ID), eq("SYSTEM"));

                NotificationRequestDTO request = captor.getValue();
                assertThat(request.getMetadatos()).isNotNull();
                assertThat(request.getMetadatos().get("codigoEvento"))
                                .isEqualTo(CodigoEventoNotificacion.SOLICITUD_ACCESO_CANCELADA.name());
                assertThat(request.getMetadatos().get("solicitudId")).isEqualTo(solicitudId.toString());
                assertThat(request.getMetadatos().get("casaId")).isEqualTo(CASA_ID.toString());
        }

        @Test
        @DisplayName("Debe reflejar en mis-casas el totalAdeudo real incluyendo recargos por morosidad aunque casa.totalAdeudo esté desactualizado")
        void testListarMisCasas_ReflejaTotalAdeudoRealConRecargosMorosidad() {
                UUID vinculacionId = UUID.randomUUID();
                CasaEntity casa = CasaEntity.builder()
                                .id(CASA_ID)
                                .tenantId(TENANT_ID)
                                .numeroIdentificador("Casa 41")
                                .saldoAFavor(java.math.BigDecimal.ZERO)
                                .totalAdeudo(new java.math.BigDecimal("100.00"))
                                .estatus(EstatusCasa.ACTIVA)
                                .build();

                UsuarioCasaEntity vinculacionPropietario = UsuarioCasaEntity.builder()
                                .id(vinculacionId)
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .tipoRelacion(TipoRelacionUsuario.PROPIETARIO)
                                .esPropietarioPrincipal(true)
                                .esFavorita(true)
                                .estatusAprobacion(EstatusAprobacion.APROBADO_ADMIN)
                                .build();

                org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(0, 50);
                org.springframework.data.domain.Page<UsuarioCasaEntity> page = new org.springframework.data.domain.PageImpl<>(
                                java.util.List.of(vinculacionPropietario), pageable, 1);

                when(usuarioCasaRepository.findByTenantIdAndUsuarioIdAndEstatusIn(any(), any(), any(), any()))
                                .thenReturn(page);
                when(usuarioCasaRepository.findPropietariosPrincipalesPorCasas(any(), any(), any()))
                                .thenReturn(java.util.List.of(vinculacionPropietario));
                when(userDirectoryService.obtenerUsuariosPorLote(any()))
                                .thenReturn(java.util.Collections.emptyMap());
                when(cargoCasaRepository.calcularTotalAdeudoPorCasas(eq(TENANT_ID), eq(java.util.Set.of(CASA_ID)), any()))
                                .thenReturn(java.util.Collections.singletonList(
                                                new Object[] { CASA_ID, new java.math.BigDecimal("102.00") }));

                org.springframework.data.domain.Page<UsuarioCasaResponseDTO> resultado = residenteWorkflowService
                                .listarMisCasas(TENANT_ID, USUARIO_SOLICITANTE, pageable);

                assertThat(resultado).isNotNull();
                assertThat(resultado.getContent()).hasSize(1);
                UsuarioCasaResponseDTO dto = resultado.getContent().get(0);
                assertThat(dto.numeroCasa()).isEqualTo("Casa 41");
                assertThat(dto.totalAdeudo()).isEqualByComparingTo(new java.math.BigDecimal("102.00"));
        }

        @Test
        @DisplayName("Debe filtrar solicitudes por criterios estructurales de BD (vivienda, tipoRelacion, rango de fechas)")
        void testListarSolicitudesPendientes_ConFiltrosEstructuralesBD() {
                UUID solicitudId = UUID.randomUUID();
                CasaEntity casa = CasaEntity.builder().id(CASA_ID).numeroIdentificador("Casa 41").calleManzana("Av. Mallorca").build();
                UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                                .id(solicitudId)
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .tipoRelacion(TipoRelacionUsuario.INQUILINO)
                                .estatusAprobacion(EstatusAprobacion.PENDIENTE)
                                .build();

                org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(0, 10);
                org.springframework.data.domain.Page<UsuarioCasaEntity> page = new org.springframework.data.domain.PageImpl<>(
                                java.util.List.of(vinculacion), pageable, 1);

                when(usuarioCasaRepository.findSolicitudesConFiltros(
                                eq(TENANT_ID),
                                eq(EstatusAprobacion.PENDIENTE),
                                eq(CASA_ID),
                                eq("Casa 41"),
                                eq(TipoRelacionUsuario.INQUILINO),
                                any(),
                                any(),
                                eq(pageable)))
                                .thenReturn(page);

                org.springframework.data.domain.Page<UsuarioCasaResponseDTO> resultado = residenteWorkflowService
                                .listarSolicitudesPendientes(
                                                TENANT_ID,
                                                CASA_ID,
                                                "Casa 41",
                                                null,
                                                null,
                                                EstatusAprobacion.PENDIENTE,
                                                TipoRelacionUsuario.INQUILINO,
                                                java.time.LocalDate.of(2026, 11, 1),
                                                java.time.LocalDate.of(2026, 11, 30),
                                                null,
                                                pageable);

                assertThat(resultado).isNotNull();
                assertThat(resultado.getContent()).hasSize(1);
                assertThat(resultado.getContent().get(0).numeroCasa()).isEqualTo("Casa 41");
        }

        @Test
        @DisplayName("Debe filtrar solicitudes mediante búsqueda híbrida (search/solicitante/contacto) sobre datos de usuario M2M")
        void testListarSolicitudesPendientes_ConBusquedaHibridaTextoM2M() {
                UUID user1 = UUID.randomUUID();
                UUID user2 = UUID.randomUUID();
                CasaEntity casa1 = CasaEntity.builder().id(CASA_ID).numeroIdentificador("Casa 41").build();
                CasaEntity casa2 = CasaEntity.builder().id(UUID.randomUUID()).numeroIdentificador("Casa 12").build();

                UsuarioCasaEntity vinc1 = UsuarioCasaEntity.builder()
                                .id(UUID.randomUUID())
                                .tenantId(TENANT_ID)
                                .usuarioId(user1)
                                .casa(casa1)
                                .tipoRelacion(TipoRelacionUsuario.PROPIETARIO)
                                .estatusAprobacion(EstatusAprobacion.PENDIENTE)
                                .build();

                UsuarioCasaEntity vinc2 = UsuarioCasaEntity.builder()
                                .id(UUID.randomUUID())
                                .tenantId(TENANT_ID)
                                .usuarioId(user2)
                                .casa(casa2)
                                .tipoRelacion(TipoRelacionUsuario.INQUILINO)
                                .estatusAprobacion(EstatusAprobacion.PENDIENTE)
                                .build();

                org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(0, 10);
                org.springframework.data.domain.Page<UsuarioCasaEntity> rawPage = new org.springframework.data.domain.PageImpl<>(
                                java.util.List.of(vinc1, vinc2));

                when(usuarioCasaRepository.findSolicitudesConFiltros(
                                eq(TENANT_ID),
                                eq(EstatusAprobacion.PENDIENTE),
                                any(),
                                any(),
                                any(),
                                any(),
                                any(),
                                any()))
                                .thenReturn(rawPage);

                com.gotremi.core.client.dto.UserSummaryDTO summary1 = new com.gotremi.core.client.dto.UserSummaryDTO(
                                user1, "michelvatre", "michel@gmail.com", "Michel", "Valencia", "Michel Valencia", "+524422264807", null, true);
                com.gotremi.core.client.dto.UserSummaryDTO summary2 = new com.gotremi.core.client.dto.UserSummaryDTO(
                                user2, "pedro.lopez", "pedro@hotmail.com", "Pedro", "López", "Pedro López", "+525511223344", null, true);

                when(userDirectoryService.obtenerUsuariosPorLote(any()))
                                .thenReturn(java.util.Map.of(user1, summary1, user2, summary2));

                org.springframework.data.domain.Page<UsuarioCasaResponseDTO> resultado = residenteWorkflowService
                                .listarSolicitudesPendientes(
                                                TENANT_ID,
                                                null,
                                                null,
                                                null,
                                                null,
                                                null,
                                                null,
                                                null,
                                                null,
                                                "4422264807",
                                                pageable);

                assertThat(resultado).isNotNull();
                assertThat(resultado.getTotalElements()).isEqualTo(1);
                assertThat(resultado.getContent().get(0).usuario().username()).isEqualTo("michelvatre");
                assertThat(resultado.getContent().get(0).numeroCasa()).isEqualTo("Casa 41");
        }

        @Test
        @DisplayName("Debe purgar documento de acreditación en Cloudflare R2 al rechazar o cancelar una solicitud")
        void testCancelarORechazarSolicitud_PurgaDocumentoDeStorageR2() {
                UUID solicitudId = UUID.randomUUID();
                String docUrl = "https://pub-r2.dev/contrato_arrendamiento.pdf";
                CasaEntity casa = CasaEntity.builder().id(CASA_ID).numeroIdentificador("Casa 21").build();
                UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                                .id(solicitudId)
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .documentoAcreditacionUrl(docUrl)
                                .estatusAprobacion(EstatusAprobacion.PENDIENTE)
                                .build();

                when(usuarioCasaRepository.findByTenantIdAndId(TENANT_ID, solicitudId))
                                .thenReturn(Optional.of(vinculacion));
                when(usuarioCasaRepository.save(any(UsuarioCasaEntity.class))).thenAnswer(i -> i.getArgument(0));

                UsuarioCasaResponseDTO response = residenteWorkflowService.cancelarSolicitud(
                                solicitudId, TENANT_ID, USUARIO_SOLICITANTE, false);

                assertThat(response.estatusAprobacion()).isEqualTo(EstatusAprobacion.RECHAZADO);
                assertThat(vinculacion.getDocumentoAcreditacionUrl()).isNull();
                verify(fileStorageService).deleteFileByUrl(
                                eq(docUrl), eq(true), eq(TENANT_ID), eq(USUARIO_SOLICITANTE.toString()), eq("127.0.0.1"));
        }

        @Test
        @DisplayName("Debe promover automáticamente al usuario a PROPIETARIO en oauth2-ms y notificar refresh en WebSocket al aprobar solicitud PROPIETARIO")
        void testResolverSolicitud_PropietarioAprobado_PromueveRolYNotificaRefresh() {
                UUID solicitudId = UUID.randomUUID();
                UUID adminId = UUID.randomUUID();
                CasaEntity casa = CasaEntity.builder().id(CASA_ID).numeroIdentificador("Casa 1").build();
                UsuarioCasaEntity solicitud = UsuarioCasaEntity.builder()
                                .id(solicitudId)
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .tipoRelacion(TipoRelacionUsuario.PROPIETARIO)
                                .esPropietarioPrincipal(true)
                                .estatusAprobacion(EstatusAprobacion.PENDIENTE)
                                .build();

                when(usuarioCasaRepository.findByTenantIdAndId(TENANT_ID, solicitudId)).thenReturn(Optional.of(solicitud));
                when(usuarioCasaRepository.save(any(UsuarioCasaEntity.class))).thenAnswer(i -> i.getArgument(0));
                when(roleSyncService.sincronizarPromocionPropietario(
                                eq(TENANT_ID), eq(USUARIO_SOLICITANTE), eq("VINCULACION_PROPIETARIO_APROBADA")))
                                .thenReturn(new M2mRoleSyncResponseDTO(
                                                UUID.randomUUID(), TENANT_ID, USUARIO_SOLICITANTE, "PROMOTE",
                                                "PROPIETARIO", true, false, 0, java.util.List.of("PROPIETARIO")));

                UsuarioCasaResponseDTO response = residenteWorkflowService.resolverSolicitud(
                                solicitudId, new AprobacionResidenteRequestDTO(true, null), TENANT_ID, adminId, true);

                assertThat(response.estatusAprobacion()).isEqualTo(EstatusAprobacion.APROBADO_ADMIN);
                verify(roleSyncService).sincronizarPromocionPropietario(
                                eq(TENANT_ID), eq(USUARIO_SOLICITANTE), eq("VINCULACION_PROPIETARIO_APROBADA"));

                ArgumentCaptor<NotificationRequestDTO> notifCaptor = ArgumentCaptor.forClass(NotificationRequestDTO.class);
                verify(notificationService).sendNotification(notifCaptor.capture(), eq(TENANT_ID), eq("SYSTEM"));
                assertThat(notifCaptor.getValue().getMetadatos().get("rolActualizado")).isEqualTo(true);
                assertThat(notifCaptor.getValue().getMetadatos().get("requiereRefreshSesion")).isEqualTo(true);
                assertThat(notifCaptor.getValue().getMetadatos().get("nuevoRol")).isEqualTo("PROPIETARIO");
        }

        @Test
        @DisplayName("No debe promover a PROPIETARIO en oauth2-ms cuando se aprueba una solicitud INQUILINO")
        void testResolverSolicitud_InquilinoAprobado_NoPromueveRol() {
                UUID solicitudId = UUID.randomUUID();
                UUID adminId = UUID.randomUUID();
                CasaEntity casa = CasaEntity.builder().id(CASA_ID).numeroIdentificador("Casa 1").build();
                UsuarioCasaEntity solicitud = UsuarioCasaEntity.builder()
                                .id(solicitudId)
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .tipoRelacion(TipoRelacionUsuario.INQUILINO)
                                .estatusAprobacion(EstatusAprobacion.PENDIENTE)
                                .build();

                when(usuarioCasaRepository.findByTenantIdAndId(TENANT_ID, solicitudId)).thenReturn(Optional.of(solicitud));
                when(usuarioCasaRepository.save(any(UsuarioCasaEntity.class))).thenAnswer(i -> i.getArgument(0));

                residenteWorkflowService.resolverSolicitud(
                                solicitudId, new AprobacionResidenteRequestDTO(true, null), TENANT_ID, adminId, true);

                org.mockito.Mockito.verifyNoInteractions(roleSyncService);
        }

        @Test
        @DisplayName("Regla inversa: Debe degradar (DEMOTE) al revocar la última casa activa como PROPIETARIO")
        void testRevocarAcceso_UltimaCasaPropietario_EjecutaDemote() {
                UUID vinculacionId = UUID.randomUUID();
                UUID adminId = UUID.randomUUID();
                CasaEntity casa = CasaEntity.builder().id(CASA_ID).numeroIdentificador("Casa 1").build();
                UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                                .id(vinculacionId)
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .tipoRelacion(TipoRelacionUsuario.PROPIETARIO)
                                .estatusAprobacion(EstatusAprobacion.APROBADO_ADMIN)
                                .build();

                when(usuarioCasaRepository.findByTenantIdAndId(TENANT_ID, vinculacionId)).thenReturn(Optional.of(vinculacion));
                when(usuarioCasaRepository.save(any(UsuarioCasaEntity.class))).thenAnswer(i -> i.getArgument(0));
                when(usuarioCasaRepository.countCasasActivasComoPropietario(
                                eq(TENANT_ID), eq(USUARIO_SOLICITANTE), eq(TipoRelacionUsuario.PROPIETARIO), any()))
                                .thenReturn(0L);
                when(roleSyncService.sincronizarDegradacionPropietario(
                                eq(TENANT_ID), eq(USUARIO_SOLICITANTE), eq("ULTIMA_CASA_PROPIETARIO_DESVINCULADA")))
                                .thenReturn(new M2mRoleSyncResponseDTO(
                                                UUID.randomUUID(), TENANT_ID, USUARIO_SOLICITANTE, "DEMOTE",
                                                "PROPIETARIO", true, true, 1, java.util.List.of("RESIDENTE")));

                residenteWorkflowService.revocarAccesoResidente(vinculacionId, TENANT_ID, adminId, true);

                verify(roleSyncService).sincronizarDegradacionPropietario(
                                eq(TENANT_ID), eq(USUARIO_SOLICITANTE), eq("ULTIMA_CASA_PROPIETARIO_DESVINCULADA"));
                ArgumentCaptor<NotificationRequestDTO> notifCaptor = ArgumentCaptor.forClass(NotificationRequestDTO.class);
                verify(notificationService).sendNotification(notifCaptor.capture(), eq(TENANT_ID), eq("SYSTEM"));
                assertThat(notifCaptor.getValue().getMetadatos().get("sesionRevocada")).isEqualTo(true);
        }

        @Test
        @DisplayName("Regla inversa: NO debe degradar si al revocar una casa el usuario aún conserva otra casa como PROPIETARIO")
        void testRevocarAcceso_ConservaOtraCasaPropietario_NoEjecutaDemote() {
                UUID vinculacionId = UUID.randomUUID();
                UUID adminId = UUID.randomUUID();
                CasaEntity casa = CasaEntity.builder().id(CASA_ID).numeroIdentificador("Casa 1").build();
                UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                                .id(vinculacionId)
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .tipoRelacion(TipoRelacionUsuario.PROPIETARIO)
                                .estatusAprobacion(EstatusAprobacion.APROBADO_ADMIN)
                                .build();

                when(usuarioCasaRepository.findByTenantIdAndId(TENANT_ID, vinculacionId)).thenReturn(Optional.of(vinculacion));
                when(usuarioCasaRepository.save(any(UsuarioCasaEntity.class))).thenAnswer(i -> i.getArgument(0));
                when(usuarioCasaRepository.countCasasActivasComoPropietario(
                                eq(TENANT_ID), eq(USUARIO_SOLICITANTE), eq(TipoRelacionUsuario.PROPIETARIO), any()))
                                .thenReturn(1L);

                residenteWorkflowService.revocarAccesoResidente(vinculacionId, TENANT_ID, adminId, true);

                org.mockito.Mockito.verifyNoInteractions(roleSyncService);
        }

        @Test
        @DisplayName("Debe degradar (DEMOTE) al cambiar la relación de PROPIETARIO a INQUILINO cuando no le quedan más casas como propietario")
        void testActualizarVinculacion_DePropietarioAInquilino_EjecutaDemote() {
                UUID vinculacionId = UUID.randomUUID();
                UUID adminId = UUID.randomUUID();
                CasaEntity casa = CasaEntity.builder().id(CASA_ID).numeroIdentificador("Casa 1").build();
                UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                                .id(vinculacionId)
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .tipoRelacion(TipoRelacionUsuario.PROPIETARIO)
                                .esPropietarioPrincipal(true)
                                .estatusAprobacion(EstatusAprobacion.APROBADO_ADMIN)
                                .build();

                when(usuarioCasaRepository.findByTenantIdAndId(TENANT_ID, vinculacionId)).thenReturn(Optional.of(vinculacion));
                when(usuarioCasaRepository.save(any(UsuarioCasaEntity.class))).thenAnswer(i -> i.getArgument(0));
                when(usuarioCasaRepository.countCasasActivasComoPropietario(
                                eq(TENANT_ID), eq(USUARIO_SOLICITANTE), eq(TipoRelacionUsuario.PROPIETARIO), any()))
                                .thenReturn(0L);

                UsuarioCasaActualizacionRequestDTO updateReq = new UsuarioCasaActualizacionRequestDTO(
                                TipoRelacionUsuario.INQUILINO, false, null);

                residenteWorkflowService.actualizarVinculacion(vinculacionId, updateReq, TENANT_ID, adminId, true);

                verify(roleSyncService).sincronizarDegradacionPropietario(
                                eq(TENANT_ID), eq(USUARIO_SOLICITANTE), eq("CAMBIO_RELACION_DEJO_DE_SER_PROPIETARIO"));
        }

        @Test
        @DisplayName("Aislamiento BOLA: Un PROPIETARIO no admin solo ve solicitudes de sus propias casas y recibe página vacía si consulta otra casa")
        void testListarSolicitudesPendientes_PropietarioSoloVeSusPropiasCasas() {
                UUID propietarioId = UUID.randomUUID();
                UUID casaPropiaId = CASA_ID;
                UUID casaAjenaId = UUID.randomUUID();
                org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(0, 10);

                when(usuarioCasaRepository.findCasaIdsPropietarioPrincipalActivo(eq(TENANT_ID), eq(propietarioId), any()))
                                .thenReturn(java.util.List.of(casaPropiaId));
                when(usuarioCasaRepository.findSolicitudesConFiltrosPorCasas(
                                eq(TENANT_ID),
                                eq(java.util.List.of(casaPropiaId)),
                                eq(EstatusAprobacion.PENDIENTE),
                                eq(casaPropiaId),
                                any(), any(), any(), any(), eq(pageable)))
                                .thenReturn(org.springframework.data.domain.Page.empty(pageable));

                org.springframework.data.domain.Page<UsuarioCasaResponseDTO> propias = residenteWorkflowService
                                .listarSolicitudesPendientes(
                                                TENANT_ID, propietarioId, false, casaPropiaId,
                                                null, null, null, null, null, null, null, null, pageable);

                assertThat(propias).isEmpty();
                verify(usuarioCasaRepository).findSolicitudesConFiltrosPorCasas(
                                eq(TENANT_ID),
                                eq(java.util.List.of(casaPropiaId)),
                                eq(EstatusAprobacion.PENDIENTE),
                                eq(casaPropiaId),
                                any(), any(), any(), any(), eq(pageable));

                org.springframework.data.domain.Page<UsuarioCasaResponseDTO> ajenas = residenteWorkflowService
                                .listarSolicitudesPendientes(
                                                TENANT_ID, propietarioId, false, casaAjenaId,
                                                null, null, null, null, null, null, null, null, pageable);

                assertThat(ajenas).isEmpty();
        }

        @Test
        @DisplayName("Documentos privados: Admin, Propietario de la casa y el propio solicitante pueden descargar; un vecino ajeno recibe Access Denied")
        void testDescargarDocumentoAcreditacion_ControlAccesoBOLA() {
                UUID vinculacionId = UUID.randomUUID();
                UUID duenoId = UUID.randomUUID();
                UUID adminId = UUID.randomUUID();
                UUID vecinoAjenoId = UUID.randomUUID();
                String storageKey = "private/tenants/" + TENANT_ID + "/ACREDITACIONES/abc-123.pdf";

                CasaEntity casa = CasaEntity.builder().id(CASA_ID).numeroIdentificador("Casa 1").build();
                UsuarioCasaEntity vinculacion = UsuarioCasaEntity.builder()
                                .id(vinculacionId)
                                .tenantId(TENANT_ID)
                                .usuarioId(USUARIO_SOLICITANTE)
                                .casa(casa)
                                .documentoAcreditacionUrl(storageKey)
                                .estatusAprobacion(EstatusAprobacion.PENDIENTE)
                                .build();

                UsuarioCasaEntity duenoVinc = UsuarioCasaEntity.builder()
                                .id(UUID.randomUUID())
                                .tenantId(TENANT_ID)
                                .usuarioId(duenoId)
                                .casa(casa)
                                .esPropietarioPrincipal(true)
                                .estatusAprobacion(EstatusAprobacion.APROBADO_ADMIN)
                                .build();

                FileDownloadDTO mockDoc = new FileDownloadDTO("pdf-bytes".getBytes(), "application/pdf", "ine.pdf", 9L);

                when(usuarioCasaRepository.findByTenantIdAndId(TENANT_ID, vinculacionId)).thenReturn(Optional.of(vinculacion));
                when(usuarioCasaRepository.findPropietarioPrincipalActivo(eq(TENANT_ID), eq(CASA_ID), any()))
                                .thenReturn(Optional.of(duenoVinc));
                when(fileStorageService.downloadFileByReference(eq(storageKey), eq(TENANT_ID), any(), eq("127.0.0.1")))
                                .thenReturn(mockDoc);

                // 1. Admin permitido
                assertThat(residenteWorkflowService.descargarDocumentoAcreditacion(vinculacionId, TENANT_ID, adminId, true, "127.0.0.1"))
                                .isEqualTo(mockDoc);

                // 2. Solicitante propio permitido
                assertThat(residenteWorkflowService.descargarDocumentoAcreditacion(vinculacionId, TENANT_ID, USUARIO_SOLICITANTE, false, "127.0.0.1"))
                                .isEqualTo(mockDoc);

                // 3. Dueño principal de la casa permitido
                assertThat(residenteWorkflowService.descargarDocumentoAcreditacion(vinculacionId, TENANT_ID, duenoId, false, "127.0.0.1"))
                                .isEqualTo(mockDoc);

                // 4. Vecino ajeno rechazado (BOLA)
                assertThatThrownBy(() -> residenteWorkflowService.descargarDocumentoAcreditacion(
                                vinculacionId, TENANT_ID, vecinoAjenoId, false, "127.0.0.1"))
                                .isInstanceOf(CondominioException.class)
                                .satisfies(ex -> assertThat(((CondominioException) ex).getCodError())
                                                .isEqualTo(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED.getCodError()));
        }

        @Test
        @DisplayName("solicitarVinculacion: Bloquea solicitud cuando la unidad tiene esAreaComun=true (ej. Caseta)")
        void solicitarVinculacion_AreaComun_LanzaExcepcion() {
                CasaEntity caseta = CasaEntity.builder()
                                .id(CASA_ID)
                                .tenantId(TENANT_ID)
                                .numeroIdentificador("Caseta")
                                .estatus(EstatusCasa.ACTIVA)
                                .esAreaComun(true)
                                .build();

                SolicitudResidenteRequestDTO req = new SolicitudResidenteRequestDTO(
                                CASA_ID,
                                TipoRelacionUsuario.PROPIETARIO,
                                false,
                                "https://r2.gotremi.com/doc.pdf"
                );

                when(casaRepository.findByTenantIdAndId(TENANT_ID, CASA_ID)).thenReturn(Optional.of(caseta));

                assertThatThrownBy(() -> residenteWorkflowService.solicitarVinculacion(
                                req, TENANT_ID, USUARIO_SOLICITANTE))
                                .isInstanceOf(CondominioException.class)
                                .satisfies(ex -> assertThat(((CondominioException) ex).getCodError())
                                                .isEqualTo(CondominioErrorCode.ERR_CASA_INACTIVA.getCodError()));
        }
}
