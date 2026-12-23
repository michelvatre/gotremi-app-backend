package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.MovimientoCajaCondominioEntity;
import com.gotremi.modules.condominio.enums.FondoCaja;
import com.gotremi.modules.condominio.enums.TipoMovimientoCaja;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MovimientoCajaCondominioRepository extends JpaRepository<MovimientoCajaCondominioEntity, UUID> {

    Page<MovimientoCajaCondominioEntity> findByTenantId(String tenantId, Pageable pageable);

    Page<MovimientoCajaCondominioEntity> findByTenantIdAndTipoMovimiento(String tenantId, TipoMovimientoCaja tipoMovimiento, Pageable pageable);

    Optional<MovimientoCajaCondominioEntity> findByTenantIdAndId(String tenantId, UUID id);

    @Query("SELECT COALESCE(SUM(m.monto), 0) FROM MovimientoCajaCondominioEntity m WHERE m.tenantId = :tenantId AND m.tipoMovimiento = :tipoMovimiento AND m.esTraspaso = false")
    BigDecimal sumMontoByTenantIdAndTipoMovimiento(@Param("tenantId") String tenantId, @Param("tipoMovimiento") TipoMovimientoCaja tipoMovimiento);

    @Query("SELECT COALESCE(SUM(m.monto), 0) FROM MovimientoCajaCondominioEntity m WHERE m.tenantId = :tenantId AND m.tipoMovimiento = :tipoMovimiento AND m.esTraspaso = false AND m.fechaMovimiento >= :desde AND m.fechaMovimiento <= :hasta")
    BigDecimal sumMontoByTenantIdAndTipoMovimientoAndFechas(
            @Param("tenantId") String tenantId,
            @Param("tipoMovimiento") TipoMovimientoCaja tipoMovimiento,
            @Param("desde") OffsetDateTime desde,
            @Param("hasta") OffsetDateTime hasta
    );

    @Query("SELECT COALESCE(SUM(m.monto), 0) FROM MovimientoCajaCondominioEntity m WHERE m.tenantId = :tenantId AND m.fondo = :fondo AND m.tipoMovimiento = :tipoMovimiento")
    BigDecimal sumMontoByTenantIdAndFondoAndTipoMovimiento(
            @Param("tenantId") String tenantId,
            @Param("fondo") FondoCaja fondo,
            @Param("tipoMovimiento") TipoMovimientoCaja tipoMovimiento
    );

    List<MovimientoCajaCondominioEntity> findByTenantIdAndTraspasoGrupoId(String tenantId, UUID traspasoGrupoId);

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
            "AND (:fondo IS NULL OR m.fondo = :fondo) " +
            "AND (CAST(:categoria AS String) IS NULL OR LOWER(m.categoria) = LOWER(CAST(:categoria AS String))) " +
            "AND (CAST(:desde AS java.time.OffsetDateTime) IS NULL OR m.fechaMovimiento >= :desde) " +
            "AND (CAST(:hasta AS java.time.OffsetDateTime) IS NULL OR m.fechaMovimiento <= :hasta) " +
            "AND (CAST(:search AS String) IS NULL " +
            "     OR LOWER(m.concepto) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')) " +
            "     OR LOWER(m.categoria) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')) " +
            "     OR (m.proveedorNombre IS NOT NULL AND LOWER(m.proveedorNombre) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))) " +
            "     OR (m.facturaFolio IS NOT NULL AND LOWER(m.facturaFolio) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))))")
    Page<MovimientoCajaCondominioEntity> findWithFilters(
            @Param("tenantId") String tenantId,
            @Param("tipoMovimiento") TipoMovimientoCaja tipoMovimiento,
            @Param("fondo") FondoCaja fondo,
            @Param("categoria") String categoria,
            @Param("desde") OffsetDateTime desde,
            @Param("hasta") OffsetDateTime hasta,
            @Param("search") String search,
            Pageable pageable
    );

    boolean existsByFacturaPdfUrlOrFacturaXmlUrl(String facturaPdfUrl, String facturaXmlUrl);

    @Query("""
        SELECT m FROM MovimientoCajaCondominioEntity m
        WHERE ((m.facturaPdfUrl IS NOT NULL AND m.facturaPdfUrl <> '')
               OR (m.facturaXmlUrl IS NOT NULL AND m.facturaXmlUrl <> ''))
          AND COALESCE(m.fechaMovimiento, m.createdAt) < :fechaLimite
    """)
    List<MovimientoCajaCondominioEntity> findMovimientosConFacturasAntiguas(
            @Param("fechaLimite") OffsetDateTime fechaLimite
    );

    @Query("""
        SELECT COALESCE(m.categoria, 'GENERAL'), COALESCE(SUM(m.monto), 0), COUNT(m.id)
        FROM MovimientoCajaCondominioEntity m
        WHERE m.tenantId = :tenantId
          AND m.tipoMovimiento = :tipoMovimiento
          AND m.esTraspaso = false
          AND m.fechaMovimiento >= :desde
          AND m.fechaMovimiento <= :hasta
        GROUP BY COALESCE(m.categoria, 'GENERAL')
        ORDER BY SUM(m.monto) DESC
    """)
    List<Object[]> sumPorCategoriaYTipoEnRango(
            @Param("tenantId") String tenantId,
            @Param("tipoMovimiento") TipoMovimientoCaja tipoMovimiento,
            @Param("desde") OffsetDateTime desde,
            @Param("hasta") OffsetDateTime hasta
    );

    List<MovimientoCajaCondominioEntity> findByTenantIdAndFechaMovimientoBetweenOrderByFechaMovimientoAsc(
            String tenantId,
            OffsetDateTime desde,
            OffsetDateTime hasta
    );
}
