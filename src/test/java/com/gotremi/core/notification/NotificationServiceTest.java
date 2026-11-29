package com.gotremi.core.notification;

import com.gotremi.core.notification.dispatcher.EmailNotificationDispatcher;
import com.gotremi.core.notification.dispatcher.WebSocketNotificationDispatcher;
import com.gotremi.core.notification.dto.NotificationDetailDTO;
import com.gotremi.core.notification.dto.NotificationRequestDTO;
import com.gotremi.core.notification.entity.NotificacionEntity;
import com.gotremi.core.notification.entity.NotificacionLecturaEntity;
import com.gotremi.core.notification.exception.NotificationException;
import com.gotremi.core.notification.repository.NotificacionLecturaRepository;
import com.gotremi.core.notification.repository.NotificacionRepository;
import com.gotremi.core.notification.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificacionRepository notificacionRepository;

    @Mock
    private NotificacionLecturaRepository notificacionLecturaRepository;

    @Mock
    private WebSocketNotificationDispatcher webSocketDispatcher;

    @Mock
    private EmailNotificationDispatcher emailDispatcher;

    @InjectMocks
    private NotificationService notificationService;

    private String tenantId;
    private String userId;

    @BeforeEach
    void setUp() {
        tenantId = "app_mTa42IY_Uucj0Pj8tm-H0g";
        userId = "b9fcf72b-3b04-4c51-8ee5-fb8fd66d128b";
    }

    @Test
    @DisplayName("Debe emitir notificación broadcast y despachar a WebSocket")
    void testSendBroadcastNotification() {
        NotificationRequestDTO request = NotificationRequestDTO.builder()
                .titulo("Aviso de mantenimiento")
                .contenido("El servicio se pausará 10 minutos.")
                .tipo("ALERTA")
                .canal("WEBSOCKET")
                .esBroadcast(true)
                .metadatos(Map.of("modulo", "SISTEMA"))
                .build();

        when(notificacionRepository.save(any(NotificacionEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        NotificationDetailDTO result = notificationService.sendNotification(request, tenantId, "michelvatre");

        assertThat(result).isNotNull();
        assertThat(result.getTitulo()).isEqualTo("Aviso de mantenimiento");
        assertThat(result.getEsBroadcast()).isTrue();
        assertThat(result.getTenantId()).isEqualTo(tenantId);
        assertThat(result.getEnviadoPor()).isEqualTo("michelvatre");

        verify(webSocketDispatcher).dispatchBroadcast(eq(tenantId), any(NotificationDetailDTO.class));
    }

    @Test
    @DisplayName("Debe fallar al emitir notificación directa sin usuario destinatario")
    void testSendDirectWithoutRecipientFails() {
        NotificationRequestDTO request = NotificationRequestDTO.builder()
                .titulo("Cobro individual")
                .contenido("Detalle de cuota...")
                .esBroadcast(false)
                .usuarioDestinoId(null)
                .build();

        assertThatThrownBy(() -> notificationService.sendNotification(request, tenantId, "admin"))
                .isInstanceOf(NotificationException.class)
                .hasMessageContaining("Debe especificar un usuario destinatario");
    }

    @Test
    @DisplayName("Debe consultar buzón paginado y calcular correctamente el estado de lectura")
    void testGetInbox() {
        UUID notifId1 = UUID.randomUUID();
        UUID notifId2 = UUID.randomUUID();

        NotificacionEntity notif1 = NotificacionEntity.builder()
                .id(notifId1)
                .tenantId(tenantId)
                .titulo("Notif 1")
                .contenido("Contenido 1")
                .createdAt(OffsetDateTime.now())
                .build();

        NotificacionEntity notif2 = NotificacionEntity.builder()
                .id(notifId2)
                .tenantId(tenantId)
                .titulo("Notif 2")
                .contenido("Contenido 2")
                .createdAt(OffsetDateTime.now())
                .build();

        Pageable pageable = PageRequest.of(0, 10);
        when(notificacionRepository.findInboxByTenantAndUser(eq(tenantId), eq(userId), eq(false), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(notif1, notif2), pageable, 2));

        NotificacionLecturaEntity lectura1 = NotificacionLecturaEntity.builder()
                .id(UUID.randomUUID())
                .notificacion(notif1)
                .usuarioId(userId)
                .leidaEn(OffsetDateTime.now())
                .build();

        when(notificacionLecturaRepository.findAllByNotificacionIdsAndUsuarioId(Set.of(notifId1, notifId2), userId))
                .thenReturn(List.of(lectura1));

        Page<NotificationDetailDTO> inbox = notificationService.getInbox(tenantId, userId, false, pageable);

        assertThat(inbox.getContent()).hasSize(2);
        assertThat(inbox.getContent().get(0).getLeida()).isTrue();
        assertThat(inbox.getContent().get(1).getLeida()).isFalse();
    }

    @Test
    @DisplayName("Debe marcar notificación como leída y emitir actualización de badge")
    void testMarkAsRead() {
        UUID notifId = UUID.randomUUID();
        NotificacionEntity notif = NotificacionEntity.builder()
                .id(notifId)
                .tenantId(tenantId)
                .titulo("Aviso")
                .contenido("Detalles...")
                .createdAt(OffsetDateTime.now())
                .build();

        when(notificacionRepository.findByIdAndTenantId(notifId, tenantId)).thenReturn(Optional.of(notif));
        when(notificacionLecturaRepository.findByNotificacionIdAndUsuarioId(notifId, userId)).thenReturn(Optional.empty());
        when(notificacionLecturaRepository.save(any(NotificacionLecturaEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(notificacionRepository.countUnreadByTenantAndUser(eq(tenantId), eq(userId), eq(false))).thenReturn(0L);

        NotificationDetailDTO result = notificationService.markAsRead(notifId, tenantId, userId);

        assertThat(result.getLeida()).isTrue();
        verify(webSocketDispatcher).dispatchBadgeUpdate(eq(userId), eq(tenantId), eq(0L), any(), any());
    }

    @Test
    @DisplayName("Debe consultar inbox para administrador invocando repositorio con esAdmin=true")
    void testGetInbox_Admin() {
        Pageable pageable = PageRequest.of(0, 10);
        when(notificacionRepository.findInboxByTenantAndUser(eq(tenantId), eq(userId), eq(true), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        Page<NotificationDetailDTO> inbox = notificationService.getInbox(tenantId, userId, true, false, pageable);

        assertThat(inbox).isNotNull();
        verify(notificacionRepository).findInboxByTenantAndUser(eq(tenantId), eq(userId), eq(true), eq(pageable));
    }

    @Test
    @DisplayName("Debe forzar esBroadcast=false y rolDestino=ADMIN cuando se emite una notificación de tipo SOLICITUD sin usuarioDestinoId")
    void testSendSolicitudNotificationWithoutRecipient_RoutesToAdminAndDisablesBroadcast() {
        NotificationRequestDTO request = NotificationRequestDTO.builder()
                .titulo("Nueva solicitud de acceso a Casa 1")
                .contenido("Un usuario ha solicitado vincularse a la Casa 1 como FAMILIAR.")
                .tipo("SOLICITUD")
                .canal("WEBSOCKET")
                .esBroadcast(true)
                .usuarioDestinoId(null)
                .build();

        when(notificacionRepository.save(any(NotificacionEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        NotificationDetailDTO result = notificationService.sendNotification(request, tenantId, "SYSTEM");

        assertThat(result).isNotNull();
        assertThat(result.getEsBroadcast()).isFalse();
        assertThat(result.getRolDestino()).isEqualTo("ADMIN");
        verify(webSocketDispatcher).dispatchAdminTopic(eq(tenantId), any(NotificationDetailDTO.class));
    }

    @Test
    @DisplayName("Debe reclasificar notificaciones históricas de solicitudes marcadas como broadcast a rolDestino=ADMIN")
    void testSanearNotificacionesSolicitudesHistoricas() {
        when(notificacionRepository.reclasificarNotificacionesSolicitudesHistoricasComoAdmin()).thenReturn(2);

        int saneadas = notificationService.sanearNotificacionesSolicitudesHistoricas();

        assertThat(saneadas).isEqualTo(2);
        verify(notificacionRepository).reclasificarNotificacionesSolicitudesHistoricasComoAdmin();
    }

    @Test
    @DisplayName("Debe marcar automáticamente como leídas las notificaciones obsoletas de revocación/rechazo de la misma casa")
    void testMarcarLeidasNotificacionesObsoletasDeCasa() {
        UUID casaTarget = UUID.randomUUID();
        UUID otraCasa = UUID.randomUUID();

        NotificacionEntity revocadaCasaTarget = NotificacionEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .usuarioDestinoId(userId)
                .titulo("Acceso revocado a Casa 1")
                .metadatosJson(Map.of("codigoEvento", "ACCESO_REVOCADO", "casaId", casaTarget.toString()))
                .createdAt(OffsetDateTime.now().minusMinutes(5))
                .build();

        NotificacionEntity revocadaOtraCasa = NotificacionEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .usuarioDestinoId(userId)
                .titulo("Acceso revocado a Casa 2")
                .metadatosJson(Map.of("codigoEvento", "ACCESO_REVOCADO", "casaId", otraCasa.toString()))
                .createdAt(OffsetDateTime.now().minusMinutes(5))
                .build();

        when(notificacionRepository.findUnreadInboxByTenantAndUser(
                eq(tenantId), eq(userId), eq(false), eq(Pageable.unpaged())))
                .thenReturn(new PageImpl<>(List.of(revocadaCasaTarget, revocadaOtraCasa)));
        when(notificacionRepository.countUnreadByTenantAndUser(tenantId, userId, false)).thenReturn(1L);

        int marcadas = notificationService.marcarLeidasNotificacionesObsoletasDeCasa(tenantId, userId, casaTarget);

        assertThat(marcadas).isEqualTo(1);
        verify(notificacionLecturaRepository).saveAll(any());
        verify(webSocketDispatcher).dispatchBadgeUpdate(
                eq(userId), eq(tenantId), eq(1L),
                eq(com.gotremi.core.notification.dto.WebSocketEventType.NOTIFICATION_READ),
                eq(null)
        );
    }
}
