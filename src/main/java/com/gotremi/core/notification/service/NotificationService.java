package com.gotremi.core.notification.service;

import com.gotremi.core.notification.dispatcher.EmailNotificationDispatcher;
import com.gotremi.core.notification.dispatcher.WebSocketNotificationDispatcher;
import com.gotremi.core.notification.dto.NotificationDetailDTO;
import com.gotremi.core.notification.dto.NotificationRequestDTO;
import com.gotremi.core.notification.dto.TipoNotificacion;
import com.gotremi.core.notification.dto.WebSocketEventType;
import com.gotremi.core.notification.entity.NotificacionEntity;
import com.gotremi.core.notification.entity.NotificacionLecturaEntity;
import com.gotremi.core.notification.exception.NotificationErrorCode;
import com.gotremi.core.notification.exception.NotificationException;
import com.gotremi.core.notification.repository.NotificacionLecturaRepository;
import com.gotremi.core.notification.repository.NotificacionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificacionRepository notificacionRepository;
    private final NotificacionLecturaRepository notificacionLecturaRepository;
    private final WebSocketNotificationDispatcher webSocketDispatcher;
    private final EmailNotificationDispatcher emailDispatcher;

    @Transactional
    public NotificationDetailDTO sendNotification(NotificationRequestDTO request, String tenantId, String senderUsername) {
        log.debug("Paso 1/5 - Validando parámetros de envío de notificación. tenantId={}, esBroadcast={}, canal={}",
                tenantId, request.getEsBroadcast(), request.getCanal());

        if (tenantId == null || tenantId.isBlank()) {
            throw new NotificationException(NotificationErrorCode.ERR_TENANT_ACCESS_DENIED);
        }

        boolean isBroadcast = Boolean.TRUE.equals(request.getEsBroadcast());
        String rolDestino = (request.getRolDestino() != null && !request.getRolDestino().isBlank())
                ? request.getRolDestino().trim()
                : null;
        boolean isRoleTargeted = rolDestino != null;
        String resolvedTipo = TipoNotificacion.fromString(request.getTipo()).name();

        // Blindaje de seguridad: Las notificaciones dirigidas a un rol (ej. ADMIN) o de tipo SOLICITUD sin usuarioDestinoId nunca deben ser broadcast público
        if (isRoleTargeted) {
            isBroadcast = false;
        } else if ("SOLICITUD".equalsIgnoreCase(resolvedTipo)
                && (request.getUsuarioDestinoId() == null || request.getUsuarioDestinoId().isBlank())) {
            rolDestino = "ADMIN";
            isRoleTargeted = true;
            isBroadcast = false;
        }

        if (!isBroadcast && !isRoleTargeted && (request.getUsuarioDestinoId() == null || request.getUsuarioDestinoId().isBlank())) {
            log.warn("Validación fallida: Notificación directa sin usuario destinatario ni rol de destino.");
            throw new NotificationException(NotificationErrorCode.ERR_RECIPIENT_REQUIRED);
        }

        log.debug("Paso 2/5 - Construyendo y persistiendo entidad NotificacionEntity.");
        final boolean finalIsBroadcast = isBroadcast;
        final String finalRolDestino = rolDestino;
        NotificacionEntity notificacion = NotificacionEntity.builder()
                .id(UUID.randomUUID())
                .tenantId(tenantId)
                .usuarioDestinoId((finalIsBroadcast || isRoleTargeted) ? null : request.getUsuarioDestinoId())
                .rolDestino(finalRolDestino)
                .emailDestino(request.getEmailDestino())
                .tipo(resolvedTipo)
                .canal(request.getCanal() != null ? request.getCanal() : "WEBSOCKET")
                .titulo(request.getTitulo())
                .contenido(request.getContenido())
                .metadatosJson(request.getMetadatos() != null ? request.getMetadatos() : Map.of())
                .esBroadcast(finalIsBroadcast)
                .enviadoPor(senderUsername != null ? senderUsername : "SYSTEM")
                .createdAt(OffsetDateTime.now())
                .build();

        NotificacionEntity saved = notificacionRepository.save(notificacion);
        log.info("Paso 3/5 - Notificación persistida exitosamente. id={}, tenantId={}, tipo={}",
                saved.getId(), tenantId, saved.getTipo());

        NotificationDetailDTO detailDTO = toDetailDTO(saved, false, null);

        // Despacho por WebSocket y Email garantizado en fase AFTER_COMMIT para evitar lecturas sucias (race condition) en el frontend
        String canal = saved.getCanal();
        boolean enviarWs = "WEBSOCKET".equalsIgnoreCase(canal) || "TODOS".equalsIgnoreCase(canal);
        boolean enviarEmail = "EMAIL".equalsIgnoreCase(canal) || "TODOS".equalsIgnoreCase(canal);
        long unreadCount = (enviarWs && !finalIsBroadcast && !"ADMIN".equalsIgnoreCase(finalRolDestino) && saved.getUsuarioDestinoId() != null)
                ? notificacionRepository.countUnreadByTenantAndUser(tenantId, saved.getUsuarioDestinoId())
                : 0L;

        ejecutarDespachoPostCommit(() -> {
            if (enviarWs) {
                log.debug("Paso 4/5 - Despachando evento en tiempo real vía WebSocket (AFTER_COMMIT).");
                if (finalIsBroadcast) {
                    webSocketDispatcher.dispatchBroadcast(tenantId, detailDTO);
                } else if ("ADMIN".equalsIgnoreCase(finalRolDestino)) {
                    webSocketDispatcher.dispatchAdminTopic(tenantId, detailDTO);
                } else if (saved.getUsuarioDestinoId() != null) {
                    webSocketDispatcher.dispatchDirect(saved.getUsuarioDestinoId(), tenantId, detailDTO, unreadCount);
                }
            }

            if (enviarEmail) {
                log.debug("Paso 5/5 - Despachando notificación por correo electrónico (AFTER_COMMIT).");
                emailDispatcher.dispatchEmail(saved.getEmailDestino(), detailDTO, saved.getMetadatosJson());
            }
        });

        log.info("Paso Final - Flujo de emisión de notificación completado exitosamente. id={}", saved.getId());
        return detailDTO;
    }

    @Transactional(readOnly = true)
    public Page<NotificationDetailDTO> getInbox(String tenantId, String userId, boolean esAdmin, boolean soloNoLeidas, Pageable pageable) {
        log.debug("Paso 1/3 - Consultando buzón de notificaciones. tenantId={}, userId={}, esAdmin={}, soloNoLeidas={}",
                tenantId, userId, esAdmin, soloNoLeidas);

        Page<NotificacionEntity> page = soloNoLeidas
                ? notificacionRepository.findUnreadInboxByTenantAndUser(tenantId, userId, esAdmin, pageable)
                : notificacionRepository.findInboxByTenantAndUser(tenantId, userId, esAdmin, pageable);

        log.debug("Paso 2/3 - Recuperando estados de lectura para {} registros obtenidos.", page.getNumberOfElements());
        Set<UUID> notifIds = page.getContent().stream()
                .map(NotificacionEntity::getId)
                .collect(Collectors.toSet());

        Map<UUID, NotificacionLecturaEntity> lecturasMap = notifIds.isEmpty()
                ? Map.of()
                : notificacionLecturaRepository.findAllByNotificacionIdsAndUsuarioId(notifIds, userId).stream()
                .collect(Collectors.toMap(l -> l.getNotificacion().getId(), l -> l));

        log.info("Paso 3/3 - Mapeando resultados del buzón. TotalElementos={}", page.getTotalElements());
        return page.map(n -> {
            NotificacionLecturaEntity lectura = lecturasMap.get(n.getId());
            boolean leida = lectura != null;
            OffsetDateTime leidaEn = lectura != null ? lectura.getLeidaEn() : null;
            return toDetailDTO(n, leida, leidaEn);
        });
    }

    @Transactional(readOnly = true)
    public Page<NotificationDetailDTO> getInbox(String tenantId, String userId, boolean soloNoLeidas, Pageable pageable) {
        return getInbox(tenantId, userId, false, soloNoLeidas, pageable);
    }

    @Transactional
    public NotificationDetailDTO markAsRead(UUID notificationId, String tenantId, String userId, boolean esAdmin) {
        log.debug("Paso 1/4 - Buscando notificación para marcar como leída. notifId={}, tenantId={}, userId={}, esAdmin={}",
                notificationId, tenantId, userId, esAdmin);

        NotificacionEntity notificacion = notificacionRepository.findByIdAndTenantId(notificationId, tenantId)
                .orElseThrow(() -> new NotificationException(NotificationErrorCode.ERR_NOTIFICATION_NOT_FOUND));

        OffsetDateTime now = OffsetDateTime.now();
        NotificacionLecturaEntity lectura = notificacionLecturaRepository
                .findByNotificacionIdAndUsuarioId(notificationId, userId)
                .orElseGet(() -> {
                    log.debug("Paso 2/4 - Creando registro de lectura en util.notificaciones_lecturas.");
                    NotificacionLecturaEntity nuevaLectura = NotificacionLecturaEntity.builder()
                            .id(UUID.randomUUID())
                            .notificacion(notificacion)
                            .tenantId(tenantId)
                            .usuarioId(userId)
                            .leidaEn(now)
                            .createdAt(now)
                            .build();
                    return notificacionLecturaRepository.save(nuevaLectura);
                });

        long unreadCount = notificacionRepository.countUnreadByTenantAndUser(tenantId, userId, esAdmin);
        NotificationDetailDTO detailDTO = toDetailDTO(notificacion, true, lectura.getLeidaEn());

        log.debug("Paso 3/4 - Emitiendo actualización de badge a WebSocket (AFTER_COMMIT). unreadCount={}", unreadCount);
        ejecutarDespachoPostCommit(() ->
                webSocketDispatcher.dispatchBadgeUpdate(userId, tenantId, unreadCount, WebSocketEventType.NOTIFICATION_READ, detailDTO)
        );

        log.info("Paso 4/4 - Notificación marcada como leída exitosamente. notifId={}", notificationId);
        return detailDTO;
    }

    @Transactional
    public NotificationDetailDTO markAsRead(UUID notificationId, String tenantId, String userId) {
        return markAsRead(notificationId, tenantId, userId, false);
    }

    @Transactional
    public long markAllAsRead(String tenantId, String userId, boolean esAdmin) {
        log.debug("Paso 1/3 - Marcando todas las notificaciones como leídas para usuario: {}, tenant: {}, esAdmin: {}", userId, tenantId, esAdmin);

        Page<NotificacionEntity> unreadPage = notificacionRepository.findUnreadInboxByTenantAndUser(
                tenantId, userId, esAdmin, Pageable.unpaged()
        );

        List<NotificacionEntity> unreadList = unreadPage.getContent();
        if (!unreadList.isEmpty()) {
            OffsetDateTime now = OffsetDateTime.now();
            List<NotificacionLecturaEntity> lecturas = unreadList.stream()
                    .map(n -> NotificacionLecturaEntity.builder()
                            .id(UUID.randomUUID())
                            .notificacion(n)
                            .tenantId(tenantId)
                            .usuarioId(userId)
                            .leidaEn(now)
                            .createdAt(now)
                            .build())
                    .toList();
            notificacionLecturaRepository.saveAll(lecturas);
            log.info("Paso 2/3 - {} notificaciones marcadas como leídas en BD.", lecturas.size());
        }

        log.debug("Paso 3/3 - Emitiendo evento ALL_NOTIFICATIONS_READ a WebSocket con contador en 0 (AFTER_COMMIT).");
        ejecutarDespachoPostCommit(() ->
                webSocketDispatcher.dispatchBadgeUpdate(userId, tenantId, 0L, WebSocketEventType.ALL_NOTIFICATIONS_READ, null)
        );

        return unreadList.size();
    }

    @Transactional
    public long markAllAsRead(String tenantId, String userId) {
        return markAllAsRead(tenantId, userId, false);
    }

    @Transactional
    public void dismissNotification(UUID notificationId, String tenantId, String userId) {
        log.debug("Paso 1/3 - Descartando notificación del buzón. notifId={}, userId={}", notificationId, userId);

        NotificacionEntity notificacion = notificacionRepository.findByIdAndTenantId(notificationId, tenantId)
                .orElseThrow(() -> new NotificationException(NotificationErrorCode.ERR_NOTIFICATION_NOT_FOUND));

        OffsetDateTime now = OffsetDateTime.now();
        NotificacionLecturaEntity lectura = notificacionLecturaRepository
                .findByNotificacionIdAndUsuarioId(notificationId, userId)
                .orElseGet(() -> NotificacionLecturaEntity.builder()
                        .id(UUID.randomUUID())
                        .notificacion(notificacion)
                        .tenantId(tenantId)
                        .usuarioId(userId)
                        .leidaEn(now)
                        .createdAt(now)
                        .build());

        lectura.setOcultaEn(now);
        notificacionLecturaRepository.save(lectura);

        long unreadCount = notificacionRepository.countUnreadByTenantAndUser(tenantId, userId);
        ejecutarDespachoPostCommit(() ->
                webSocketDispatcher.dispatchBadgeUpdate(userId, tenantId, unreadCount, WebSocketEventType.NOTIFICATION_DISMISSED, null)
        );

        log.info("Paso 3/3 - Notificación descartada exitosamente. notifId={}", notificationId);
    }

    private void ejecutarDespachoPostCommit(Runnable dispatchAction) {
        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatchAction.run();
                }
            });
        } else {
            dispatchAction.run();
        }
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(String tenantId, String userId, boolean esAdmin) {
        log.debug("Consultando contador de no leídas para usuario: {}, tenant: {}, esAdmin: {}", userId, tenantId, esAdmin);
        return notificacionRepository.countUnreadByTenantAndUser(tenantId, userId, esAdmin);
    }

    @Transactional(readOnly = true)
    public long getUnreadCount(String tenantId, String userId) {
        return getUnreadCount(tenantId, userId, false);
    }

    @Transactional
    public int marcarLeidasNotificacionesObsoletasDeCasa(String tenantId, String userId, UUID casaId) {
        if (tenantId == null || tenantId.isBlank() || userId == null || userId.isBlank() || casaId == null) {
            return 0;
        }
        String casaIdStr = casaId.toString();
        Page<NotificacionEntity> unreadPage = notificacionRepository.findUnreadInboxByTenantAndUser(
                tenantId, userId, false, Pageable.unpaged()
        );
        if (unreadPage == null || unreadPage.isEmpty()) {
            return 0;
        }

        OffsetDateTime now = OffsetDateTime.now();
        List<NotificacionLecturaEntity> lecturas = unreadPage.getContent().stream()
                .filter(n -> userId.equals(n.getUsuarioDestinoId()))
                .filter(n -> esNotificacionObsoletaDeCasa(n, casaIdStr))
                .map(n -> NotificacionLecturaEntity.builder()
                        .id(UUID.randomUUID())
                        .notificacion(n)
                        .tenantId(tenantId)
                        .usuarioId(userId)
                        .leidaEn(now)
                        .createdAt(now)
                        .build())
                .toList();

        if (lecturas.isEmpty()) {
            return 0;
        }

        notificacionLecturaRepository.saveAll(lecturas);
        long unreadCount = notificacionRepository.countUnreadByTenantAndUser(tenantId, userId, false);
        ejecutarDespachoPostCommit(() ->
                webSocketDispatcher.dispatchBadgeUpdate(userId, tenantId, unreadCount, WebSocketEventType.NOTIFICATION_READ, null)
        );
        log.info("Notificaciones obsoletas de casa marcadas como leídas automáticamente: count={}, casaId={}, userId={}",
                lecturas.size(), casaIdStr, userId);
        return lecturas.size();
    }

    private boolean esNotificacionObsoletaDeCasa(NotificacionEntity n, String casaIdStr) {
        Map<String, Object> meta = n.getMetadatosJson();
        if (meta == null || !casaIdStr.equals(String.valueOf(meta.get("casaId")))) {
            return false;
        }
        Object codigo = meta.get("codigoEvento");
        if (codigo != null) {
            String codeStr = codigo.toString();
            if ("ACCESO_REVOCADO".equals(codeStr) || "SOLICITUD_ACCESO_RECHAZADA".equals(codeStr)) {
                return true;
            }
        }
        String titulo = n.getTitulo();
        return titulo != null && (titulo.startsWith("Acceso revocado a ") || titulo.startsWith("Solicitud de acceso no aprobada"));
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public int sanearNotificacionesSolicitudesHistoricas() {
        try {
            int reclasificadas = notificacionRepository.reclasificarNotificacionesSolicitudesHistoricasComoAdmin();
            if (reclasificadas > 0) {
                log.info("Saneamiento de notificaciones completado: {} notificaciones históricas de solicitudes fueron reclasificadas a rolDestino='ADMIN' (esBroadcast=false).",
                        reclasificadas);
            }
            return reclasificadas;
        } catch (Exception e) {
            log.warn("No se pudo ejecutar el saneamiento automático de notificaciones históricas: {}", e.getMessage());
            return 0;
        }
    }

    private static final Set<String> EMAIL_BRANDING_KEYS = Set.of(
            "logourl", "logo_url",
            "tenantnombre", "tenant_nombre",
            "colorprimario", "color_primario",
            "botontexto", "boton_texto",
            "botonurl", "boton_url"
    );

    private Map<String, Object> sanitizeMetadataForClient(Map<String, Object> raw) {
        if (raw == null || raw.isEmpty()) {
            return Map.of();
        }
        return raw.entrySet().stream()
                .filter(e -> e.getKey() != null && !EMAIL_BRANDING_KEYS.contains(e.getKey().toLowerCase().replace("-", "")))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    private NotificationDetailDTO toDetailDTO(NotificacionEntity entity, boolean leida, OffsetDateTime leidaEn) {
        return NotificationDetailDTO.builder()
                .id(entity.getId())
                .tenantId(entity.getTenantId())
                .usuarioDestinoId(entity.getUsuarioDestinoId())
                .rolDestino(entity.getRolDestino())
                .emailDestino(entity.getEmailDestino())
                .tipo(entity.getTipo())
                .canal(entity.getCanal())
                .titulo(entity.getTitulo())
                .contenido(entity.getContenido())
                .metadatos(sanitizeMetadataForClient(entity.getMetadatosJson()))
                .esBroadcast(entity.getEsBroadcast())
                .enviadoPor(entity.getEnviadoPor())
                .leida(leida)
                .leidaEn(leidaEn)
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
