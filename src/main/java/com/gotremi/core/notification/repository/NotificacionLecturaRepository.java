package com.gotremi.core.notification.repository;

import com.gotremi.core.notification.entity.NotificacionLecturaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface NotificacionLecturaRepository extends JpaRepository<NotificacionLecturaEntity, UUID> {

    @Query("SELECT l FROM NotificacionLecturaEntity l WHERE l.notificacion.id = :notificacionId AND l.usuarioId = :usuarioId")
    Optional<NotificacionLecturaEntity> findByNotificacionIdAndUsuarioId(
            @Param("notificacionId") UUID notificacionId,
            @Param("usuarioId") String usuarioId
    );

    @Query("SELECT l FROM NotificacionLecturaEntity l WHERE l.notificacion.id IN :notificacionIds AND l.usuarioId = :usuarioId")
    List<NotificacionLecturaEntity> findAllByNotificacionIdsAndUsuarioId(
            @Param("notificacionIds") Set<UUID> notificacionIds,
            @Param("usuarioId") String usuarioId
    );

    boolean existsByNotificacionIdAndUsuarioId(UUID notificacionId, String usuarioId);
}
