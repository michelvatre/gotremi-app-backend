package com.gotremi.core.notification.repository;

import com.gotremi.core.notification.entity.NotificacionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface NotificacionRepository extends JpaRepository<NotificacionEntity, UUID> {

    @Query("""
        SELECT n FROM NotificacionEntity n
        WHERE n.tenantId = :tenantId
          AND (
              n.usuarioDestinoId = :usuarioId
              OR (
                  :esAdmin = true
                  AND (
                      n.rolDestino = 'ADMIN'
                      OR (n.usuarioDestinoId IS NULL AND (n.tipo = 'SOLICITUD' OR n.titulo LIKE 'Nueva solicitud de acceso%' OR n.titulo LIKE 'Solicitud cancelada en%'))
                  )
              )
              OR (
                  n.esBroadcast = true
                  AND n.rolDestino IS NULL
                  AND n.tipo <> 'SOLICITUD'
                  AND n.titulo NOT LIKE 'Nueva solicitud de acceso%'
                  AND n.titulo NOT LIKE 'Solicitud cancelada en%'
                  AND (
                      :esAdmin = true
                      OR EXISTS (
                          SELECT 1 FROM com.gotremi.modules.condominio.entity.UsuarioCasaEntity uc
                          WHERE uc.tenantId = n.tenantId
                            AND CAST(uc.usuarioId AS string) = :usuarioId
                            AND uc.estatusAprobacion IN (
                                com.gotremi.modules.condominio.enums.EstatusAprobacion.APROBADO_ADMIN,
                                com.gotremi.modules.condominio.enums.EstatusAprobacion.APROBADO_DUENO
                            )
                            AND (uc.fechaAprobacion IS NULL OR n.createdAt >= uc.fechaAprobacion)
                      )
                  )
              )
          )
          AND NOT EXISTS (
              SELECT 1 FROM NotificacionLecturaEntity l
              WHERE l.notificacion = n
                AND l.usuarioId = :usuarioId
                AND l.ocultaEn IS NOT NULL
          )
        ORDER BY n.createdAt DESC
    """)
    Page<NotificacionEntity> findInboxByTenantAndUser(
            @Param("tenantId") String tenantId,
            @Param("usuarioId") String usuarioId,
            @Param("esAdmin") boolean esAdmin,
            Pageable pageable
    );

    @Query("""
        SELECT n FROM NotificacionEntity n
        WHERE n.tenantId = :tenantId
          AND (
              n.usuarioDestinoId = :usuarioId
              OR (
                  :esAdmin = true
                  AND (
                      n.rolDestino = 'ADMIN'
                      OR (n.usuarioDestinoId IS NULL AND (n.tipo = 'SOLICITUD' OR n.titulo LIKE 'Nueva solicitud de acceso%' OR n.titulo LIKE 'Solicitud cancelada en%'))
                  )
              )
              OR (
                  n.esBroadcast = true
                  AND n.rolDestino IS NULL
                  AND n.tipo <> 'SOLICITUD'
                  AND n.titulo NOT LIKE 'Nueva solicitud de acceso%'
                  AND n.titulo NOT LIKE 'Solicitud cancelada en%'
                  AND (
                      :esAdmin = true
                      OR EXISTS (
                          SELECT 1 FROM com.gotremi.modules.condominio.entity.UsuarioCasaEntity uc
                          WHERE uc.tenantId = n.tenantId
                            AND CAST(uc.usuarioId AS string) = :usuarioId
                            AND uc.estatusAprobacion IN (
                                com.gotremi.modules.condominio.enums.EstatusAprobacion.APROBADO_ADMIN,
                                com.gotremi.modules.condominio.enums.EstatusAprobacion.APROBADO_DUENO
                            )
                            AND (uc.fechaAprobacion IS NULL OR n.createdAt >= uc.fechaAprobacion)
                      )
                  )
              )
          )
          AND NOT EXISTS (
              SELECT 1 FROM NotificacionLecturaEntity l
              WHERE l.notificacion = n
                AND l.usuarioId = :usuarioId
                AND (l.leidaEn IS NOT NULL OR l.ocultaEn IS NOT NULL)
          )
        ORDER BY n.createdAt DESC
    """)
    Page<NotificacionEntity> findUnreadInboxByTenantAndUser(
            @Param("tenantId") String tenantId,
            @Param("usuarioId") String usuarioId,
            @Param("esAdmin") boolean esAdmin,
            Pageable pageable
    );

    @Query("""
        SELECT COUNT(n) FROM NotificacionEntity n
        WHERE n.tenantId = :tenantId
          AND (
              n.usuarioDestinoId = :usuarioId
              OR (
                  :esAdmin = true
                  AND (
                      n.rolDestino = 'ADMIN'
                      OR (n.usuarioDestinoId IS NULL AND (n.tipo = 'SOLICITUD' OR n.titulo LIKE 'Nueva solicitud de acceso%' OR n.titulo LIKE 'Solicitud cancelada en%'))
                  )
              )
              OR (
                  n.esBroadcast = true
                  AND n.rolDestino IS NULL
                  AND n.tipo <> 'SOLICITUD'
                  AND n.titulo NOT LIKE 'Nueva solicitud de acceso%'
                  AND n.titulo NOT LIKE 'Solicitud cancelada en%'
                  AND (
                      :esAdmin = true
                      OR EXISTS (
                          SELECT 1 FROM com.gotremi.modules.condominio.entity.UsuarioCasaEntity uc
                          WHERE uc.tenantId = n.tenantId
                            AND CAST(uc.usuarioId AS string) = :usuarioId
                            AND uc.estatusAprobacion IN (
                                com.gotremi.modules.condominio.enums.EstatusAprobacion.APROBADO_ADMIN,
                                com.gotremi.modules.condominio.enums.EstatusAprobacion.APROBADO_DUENO
                            )
                            AND (uc.fechaAprobacion IS NULL OR n.createdAt >= uc.fechaAprobacion)
                      )
                  )
              )
          )
          AND NOT EXISTS (
              SELECT 1 FROM NotificacionLecturaEntity l
              WHERE l.notificacion = n
                AND l.usuarioId = :usuarioId
                AND (l.leidaEn IS NOT NULL OR l.ocultaEn IS NOT NULL)
          )
    """)
    long countUnreadByTenantAndUser(
            @Param("tenantId") String tenantId,
            @Param("usuarioId") String usuarioId,
            @Param("esAdmin") boolean esAdmin
    );

    @Modifying
    @Query("""
        UPDATE NotificacionEntity n
        SET n.esBroadcast = false,
            n.rolDestino = 'ADMIN'
        WHERE n.esBroadcast = true
          AND n.usuarioDestinoId IS NULL
          AND (n.rolDestino IS NULL OR n.rolDestino = 'ADMIN')
          AND (n.tipo = 'SOLICITUD'
               OR n.titulo LIKE 'Nueva solicitud de acceso%'
               OR n.titulo LIKE 'Solicitud cancelada en%')
    """)
    int reclasificarNotificacionesSolicitudesHistoricasComoAdmin();

    default Page<NotificacionEntity> findInboxByTenantAndUser(String tenantId, String usuarioId, Pageable pageable) {
        return findInboxByTenantAndUser(tenantId, usuarioId, false, pageable);
    }

    default Page<NotificacionEntity> findUnreadInboxByTenantAndUser(String tenantId, String usuarioId, Pageable pageable) {
        return findUnreadInboxByTenantAndUser(tenantId, usuarioId, false, pageable);
    }

    default long countUnreadByTenantAndUser(String tenantId, String usuarioId) {
        return countUnreadByTenantAndUser(tenantId, usuarioId, false);
    }

    Optional<NotificacionEntity> findByIdAndTenantId(UUID id, String tenantId);
}
