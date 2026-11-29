package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.MovimientoCajaCondominioEntity;
import com.gotremi.modules.condominio.enums.TipoMovimientoCaja;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

public interface MovimientoCajaCondominioRepository extends JpaRepository<MovimientoCajaCondominioEntity, UUID> {

    Page<MovimientoCajaCondominioEntity> findByTenantId(String tenantId, Pageable pageable);

    Page<MovimientoCajaCondominioEntity> findByTenantIdAndTipoMovimiento(String tenantId, TipoMovimientoCaja tipoMovimiento, Pageable pageable);

    Optional<MovimientoCajaCondominioEntity> findByTenantIdAndId(String tenantId, UUID id);

    @Query("SELECT COALESCE(SUM(m.monto), 0) FROM MovimientoCajaCondominioEntity m WHERE m.tenantId = :tenantId AND m.tipoMovimiento = :tipoMovimiento")
    BigDecimal sumMontoByTenantIdAndTipoMovimiento(@Param("tenantId") String tenantId, @Param("tipoMovimiento") TipoMovimientoCaja tipoMovimiento);

    @Query("SELECT COALESCE(SUM(m.monto), 0) FROM MovimientoCajaCondominioEntity m WHERE m.tenantId = :tenantId AND m.tipoMovimiento = :tipoMovimiento AND m.fechaMovimiento >= :desde AND m.fechaMovimiento <= :hasta")
    BigDecimal sumMontoByTenantIdAndTipoMovimientoAndFechas(
            @Param("tenantId") String tenantId,
            @Param("tipoMovimiento") TipoMovimientoCaja tipoMovimiento,
            @Param("desde") OffsetDateTime desde,
            @Param("hasta") OffsetDateTime hasta
    );

    @Query("SELECT COUNT(m) FROM MovimientoCajaCondominioEntity m WHERE m.tenantId = :tenantId")
    long countByTenantId(@Param("tenantId") String tenantId);

    @Query("SELECT COUNT(m) FROM MovimientoCajaCondominioEntity m WHERE m.tenantId = :tenantId AND m.fechaMovimiento >= :desde AND m.fechaMovimiento <= :hasta")
    long countByTenantIdAndFechas(
            @Param("tenantId") String tenantId,
            @Param("desde") OffsetDateTime desde,
            @Param("hasta") OffsetDateTime hasta
    );

    @Query("SELECT m FROM MovimientoCajaCondominioEntity m WHERE m.tenantId = :tenantId " +
            "AND (:tipoMovimiento IS NULL OR m.tipoMovimiento = :tipoMovimiento) " +
            "AND (:categoria IS NULL OR LOWER(m.categoria) = LOWER(:categoria)) " +
            "AND (CAST(:desde AS java.time.OffsetDateTime) IS NULL OR m.fechaMovimiento >= :desde) " +
            "AND (CAST(:hasta AS java.time.OffsetDateTime) IS NULL OR m.fechaMovimiento <= :hasta)")
    Page<MovimientoCajaCondominioEntity> findWithFilters(
            @Param("tenantId") String tenantId,
            @Param("tipoMovimiento") TipoMovimientoCaja tipoMovimiento,
            @Param("categoria") String categoria,
            @Param("desde") OffsetDateTime desde,
            @Param("hasta") OffsetDateTime hasta,
            Pageable pageable
    );
}
