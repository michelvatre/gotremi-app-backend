package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.ReservaAmenidadEntity;
import com.gotremi.modules.condominio.enums.EstatusReserva;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReservaAmenidadRepository extends JpaRepository<ReservaAmenidadEntity, UUID>, JpaSpecificationExecutor<ReservaAmenidadEntity> {

    Optional<ReservaAmenidadEntity> findByTenantIdAndId(String tenantId, UUID id);

    Page<ReservaAmenidadEntity> findByTenantIdAndAmenidadId(String tenantId, UUID amenidadId, Pageable pageable);

    Page<ReservaAmenidadEntity> findByTenantIdAndCasaId(String tenantId, UUID casaId, Pageable pageable);

    Page<ReservaAmenidadEntity> findByTenantIdAndUsuarioSolicitanteId(String tenantId, UUID usuarioSolicitanteId, Pageable pageable);

    @Query("""
        SELECT COUNT(r) > 0 FROM ReservaAmenidadEntity r
        WHERE r.tenantId = :tenantId
          AND r.amenidad.id = :amenidadId
          AND r.fechaEvento = :fechaEvento
          AND r.estatus NOT IN :estatusExcluidos
          AND (:horaInicio < r.horaFin AND :horaFin > r.horaInicio)
    """)
    boolean existsOverlapping(
            @Param("tenantId") String tenantId,
            @Param("amenidadId") UUID amenidadId,
            @Param("fechaEvento") LocalDate fechaEvento,
            @Param("horaInicio") LocalTime horaInicio,
            @Param("horaFin") LocalTime horaFin,
            @Param("estatusExcluidos") Collection<EstatusReserva> estatusExcluidos
    );

    java.util.List<ReservaAmenidadEntity> findByTenantIdAndCasaIdAndFechaEventoGreaterThanEqualOrderByFechaEventoAscHoraInicioAsc(
            String tenantId,
            UUID casaId,
            LocalDate fechaEvento
    );

    boolean existsByTenantIdAndAmenidadIdAndFechaEventoGreaterThanEqualAndEstatusNotIn(
            String tenantId,
            UUID amenidadId,
            LocalDate fechaDesde,
            Collection<EstatusReserva> estatusExcluidos
    );

    long countByTenantIdAndEstatus(String tenantId, EstatusReserva estatus);

    List<ReservaAmenidadEntity> findByTenantIdAndFechaEventoGreaterThanEqualAndEstatusNotInOrderByFechaEventoAscHoraInicioAsc(
            String tenantId,
            LocalDate fechaDesde,
            Collection<EstatusReserva> estatusExcluidos,
            Pageable pageable
    );
}
