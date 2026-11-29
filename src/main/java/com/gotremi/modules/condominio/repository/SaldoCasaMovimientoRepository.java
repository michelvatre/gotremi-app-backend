package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.SaldoCasaMovimientoEntity;
import com.gotremi.modules.condominio.enums.TipoMovimientoSaldo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SaldoCasaMovimientoRepository extends JpaRepository<SaldoCasaMovimientoEntity, UUID> {

    Optional<SaldoCasaMovimientoEntity> findByTenantIdAndId(String tenantId, UUID id);

    @Query(
            value = """
                SELECT s FROM SaldoCasaMovimientoEntity s
                JOIN FETCH s.casa c
                WHERE s.tenantId = :tenantId
                  AND s.casa.id = :casaId
                  AND (:tipoMovimiento IS NULL OR s.tipoMovimiento = :tipoMovimiento)
            """,
            countQuery = """
                SELECT COUNT(s) FROM SaldoCasaMovimientoEntity s
                WHERE s.tenantId = :tenantId
                  AND s.casa.id = :casaId
                  AND (:tipoMovimiento IS NULL OR s.tipoMovimiento = :tipoMovimiento)
            """
    )
    Page<SaldoCasaMovimientoEntity> findByTenantIdAndCasaIdAndTipoMovimiento(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId,
            @Param("tipoMovimiento") TipoMovimientoSaldo tipoMovimiento,
            Pageable pageable
    );

    @Query(
            value = """
                SELECT s FROM SaldoCasaMovimientoEntity s
                JOIN FETCH s.casa c
                WHERE s.tenantId = :tenantId
                  AND s.casa.id = :casaId
                  AND (:tipoMovimiento IS NULL OR s.tipoMovimiento = :tipoMovimiento)
                  AND (CAST(:search AS String) IS NULL OR LOWER(s.motivo) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
                  AND (CAST(:desde AS java.time.OffsetDateTime) IS NULL OR s.fechaMovimiento >= :desde)
                  AND (CAST(:hasta AS java.time.OffsetDateTime) IS NULL OR s.fechaMovimiento <= :hasta)
            """,
            countQuery = """
                SELECT COUNT(s) FROM SaldoCasaMovimientoEntity s
                WHERE s.tenantId = :tenantId
                  AND s.casa.id = :casaId
                  AND (:tipoMovimiento IS NULL OR s.tipoMovimiento = :tipoMovimiento)
                  AND (CAST(:search AS String) IS NULL OR LOWER(s.motivo) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
                  AND (CAST(:desde AS java.time.OffsetDateTime) IS NULL OR s.fechaMovimiento >= :desde)
                  AND (CAST(:hasta AS java.time.OffsetDateTime) IS NULL OR s.fechaMovimiento <= :hasta)
            """
    )
    Page<SaldoCasaMovimientoEntity> findMovimientosConFiltros(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId,
            @Param("tipoMovimiento") TipoMovimientoSaldo tipoMovimiento,
            @Param("search") String search,
            @Param("desde") OffsetDateTime desde,
            @Param("hasta") OffsetDateTime hasta,
            Pageable pageable
    );

    @Query("""
        SELECT s FROM SaldoCasaMovimientoEntity s
        JOIN FETCH s.casa c
        WHERE s.tenantId = :tenantId
          AND s.casa.id = :casaId
          AND s.fechaMovimiento >= :fechaInicio
          AND s.fechaMovimiento <= :fechaFin
        ORDER BY s.fechaMovimiento ASC
    """)
    List<SaldoCasaMovimientoEntity> findMovimientosPorCasaYRangoFechas(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId,
            @Param("fechaInicio") OffsetDateTime fechaInicio,
            @Param("fechaFin") OffsetDateTime fechaFin
    );

    @Query("""
        SELECT s FROM SaldoCasaMovimientoEntity s
        JOIN FETCH s.casa c
        WHERE s.tenantId = :tenantId
          AND s.tipoMovimiento = com.gotremi.modules.condominio.enums.TipoMovimientoSaldo.CARGO
          AND s.esReversado = false
          AND s.pagoId IS NULL
          AND s.cargoCasaId IS NOT NULL
        ORDER BY s.fechaMovimiento ASC
    """)
    List<SaldoCasaMovimientoEntity> findMovimientosAmortizacionSinPagoPorTenant(
            @Param("tenantId") String tenantId
    );

    @Query("""
        SELECT s FROM SaldoCasaMovimientoEntity s
        JOIN FETCH s.casa c
        WHERE s.tipoMovimiento = com.gotremi.modules.condominio.enums.TipoMovimientoSaldo.CARGO
          AND s.esReversado = false
          AND s.pagoId IS NULL
          AND s.cargoCasaId IS NOT NULL
        ORDER BY s.fechaMovimiento ASC
    """)
    List<SaldoCasaMovimientoEntity> findAllMovimientosAmortizacionSinPago();

    @Query("""
        SELECT s FROM SaldoCasaMovimientoEntity s
        WHERE s.tenantId = :tenantId
          AND s.cargoCasaId = :cargoCasaId
          AND s.tipoMovimiento = com.gotremi.modules.condominio.enums.TipoMovimientoSaldo.CARGO
          AND s.esReversado = false
    """)
    List<SaldoCasaMovimientoEntity> findAmortizacionesActivasPorCargo(
            @Param("tenantId") String tenantId,
            @Param("cargoCasaId") UUID cargoCasaId
    );

    boolean existsByTenantIdAndCargoCasaIdAndPagoIdAndTipoMovimientoAndEsReversadoFalse(
            String tenantId,
            UUID cargoCasaId,
            UUID pagoId,
            TipoMovimientoSaldo tipoMovimiento
    );

    @Query("""
        SELECT s FROM SaldoCasaMovimientoEntity s
        JOIN FETCH s.casa c
        WHERE s.tipoMovimiento = com.gotremi.modules.condominio.enums.TipoMovimientoSaldo.ABONO
          AND s.esReversado = false
          AND s.cargoCasaId IS NOT NULL
        ORDER BY s.fechaMovimiento ASC
    """)
    List<SaldoCasaMovimientoEntity> findAllBonificacionesPorCancelacionCargoActivas();
}
