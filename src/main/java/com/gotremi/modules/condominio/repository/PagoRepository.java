package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.dto.PagoKpiResponseDTO;
import com.gotremi.modules.condominio.entity.PagoEntity;
import com.gotremi.modules.condominio.enums.EstatusPago;
import com.gotremi.modules.condominio.enums.MetodoPago;
import com.gotremi.modules.condominio.enums.TipoOperacionPago;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PagoRepository extends JpaRepository<PagoEntity, UUID> {

    List<PagoEntity> findTop5ByTenantIdAndCasaIdOrderByCreatedAtDesc(String tenantId, UUID casaId);

    Optional<PagoEntity> findByTenantIdAndId(String tenantId, UUID id);

    Optional<PagoEntity> findByTenantIdAndFolioTransaccion(String tenantId, String folioTransaccion);

    Optional<PagoEntity> findByFolioTransaccion(String folioTransaccion);

    Optional<PagoEntity> findByTenantIdAndPreferenceIdPasarela(String tenantId, String preferenceIdPasarela);

    Optional<PagoEntity> findByTenantIdAndTransaccionPasarelaId(String tenantId, String transaccionPasarelaId);

    Optional<PagoEntity> findByPreferenceIdPasarela(String preferenceIdPasarela);

    Optional<PagoEntity> findByTransaccionPasarelaId(String transaccionPasarelaId);

    Page<PagoEntity> findByTenantId(String tenantId, Pageable pageable);

    Page<PagoEntity> findByTenantIdAndCasaId(String tenantId, UUID casaId, Pageable pageable);

    Page<PagoEntity> findByTenantIdAndCasaIdAndEstatusPago(String tenantId, UUID casaId, EstatusPago estatusPago, Pageable pageable);

    Page<PagoEntity> findByTenantIdAndEstatusPago(String tenantId, EstatusPago estatusPago, Pageable pageable);

    long countByTenantIdAndEstatusPago(String tenantId, EstatusPago estatusPago);

    List<PagoEntity> findByTenantIdAndCasaIdAndEstatusPago(String tenantId, UUID casaId, EstatusPago estatusPago);

    List<PagoEntity> findByEstatusPagoAndMetodoPagoAndCreatedAtBetween(EstatusPago estatusPago, MetodoPago metodoPago, OffsetDateTime desde, OffsetDateTime hasta);

    List<PagoEntity> findByEstatusPagoAndMetodoPagoAndCreatedAtBefore(EstatusPago estatusPago, MetodoPago metodoPago, OffsetDateTime fechaLimite);

    @Query(value = """
        SELECT p FROM PagoEntity p
        LEFT JOIN FETCH p.casa c
        WHERE p.tenantId = :tenantId
          AND (:casaId IS NULL OR p.casa.id = :casaId)
          AND (:estatusPago IS NULL OR p.estatusPago = :estatusPago)
          AND (CAST(:desde AS java.time.OffsetDateTime) IS NULL OR p.fechaOperacion >= :desde)
          AND (CAST(:hasta AS java.time.OffsetDateTime) IS NULL OR p.fechaOperacion <= :hasta)
          AND (CAST(:search AS String) IS NULL
               OR LOWER(p.folioTransaccion) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
               OR LOWER(c.numeroIdentificador) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
               OR (c.calleManzana IS NOT NULL AND LOWER(c.calleManzana) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR (p.referenciaBancaria IS NOT NULL AND LOWER(p.referenciaBancaria) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR (p.claveRastreoSpei IS NOT NULL AND LOWER(p.claveRastreoSpei) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR (p.bancoOrigen IS NOT NULL AND LOWER(p.bancoOrigen) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR (p.transaccionPasarelaId IS NOT NULL AND LOWER(p.transaccionPasarelaId) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR EXISTS (
                   SELECT 1 FROM PagoDetalleCargoEntity pd
                   JOIN pd.cargoCasa cc
                   WHERE pd.pago.id = p.id
                     AND pd.tenantId = p.tenantId
                     AND LOWER(cc.concepto) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
               ))
    """,
    countQuery = """
        SELECT COUNT(p) FROM PagoEntity p
        LEFT JOIN p.casa c
        WHERE p.tenantId = :tenantId
          AND (:casaId IS NULL OR p.casa.id = :casaId)
          AND (:estatusPago IS NULL OR p.estatusPago = :estatusPago)
          AND (CAST(:desde AS java.time.OffsetDateTime) IS NULL OR p.fechaOperacion >= :desde)
          AND (CAST(:hasta AS java.time.OffsetDateTime) IS NULL OR p.fechaOperacion <= :hasta)
          AND (CAST(:search AS String) IS NULL
               OR LOWER(p.folioTransaccion) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
               OR LOWER(c.numeroIdentificador) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
               OR (c.calleManzana IS NOT NULL AND LOWER(c.calleManzana) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR (p.referenciaBancaria IS NOT NULL AND LOWER(p.referenciaBancaria) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR (p.claveRastreoSpei IS NOT NULL AND LOWER(p.claveRastreoSpei) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR (p.bancoOrigen IS NOT NULL AND LOWER(p.bancoOrigen) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR (p.transaccionPasarelaId IS NOT NULL AND LOWER(p.transaccionPasarelaId) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR EXISTS (
                   SELECT 1 FROM PagoDetalleCargoEntity pd
                   JOIN pd.cargoCasa cc
                   WHERE pd.pago.id = p.id
                     AND pd.tenantId = p.tenantId
                     AND LOWER(cc.concepto) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
               ))
    """)
    Page<PagoEntity> findWithFilters(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId,
            @Param("estatusPago") EstatusPago estatusPago,
            @Param("desde") OffsetDateTime desde,
            @Param("hasta") OffsetDateTime hasta,
            @Param("search") String search,
            Pageable pageable
    );

    @Query(value = """
        SELECT p FROM PagoEntity p
        LEFT JOIN FETCH p.casa c
        WHERE p.tenantId = :tenantId
          AND (:casaId IS NULL OR p.casa.id = :casaId)
          AND (:estatusPago IS NULL OR p.estatusPago = :estatusPago)
          AND (:metodoPago IS NULL OR p.metodoPago = :metodoPago)
          AND (:tipoOperacion IS NULL OR p.tipoOperacion = :tipoOperacion)
          AND (CAST(:desde AS java.time.OffsetDateTime) IS NULL OR p.fechaOperacion >= :desde)
          AND (CAST(:hasta AS java.time.OffsetDateTime) IS NULL OR p.fechaOperacion <= :hasta)
          AND (CAST(:search AS String) IS NULL
               OR LOWER(p.folioTransaccion) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
               OR LOWER(c.numeroIdentificador) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
               OR (c.calleManzana IS NOT NULL AND LOWER(c.calleManzana) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR (p.referenciaBancaria IS NOT NULL AND LOWER(p.referenciaBancaria) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR (p.claveRastreoSpei IS NOT NULL AND LOWER(p.claveRastreoSpei) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR (p.bancoOrigen IS NOT NULL AND LOWER(p.bancoOrigen) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR (p.transaccionPasarelaId IS NOT NULL AND LOWER(p.transaccionPasarelaId) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR EXISTS (
                   SELECT 1 FROM PagoDetalleCargoEntity pd
                   JOIN pd.cargoCasa cc
                   WHERE pd.pago.id = p.id
                     AND pd.tenantId = p.tenantId
                     AND LOWER(cc.concepto) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
               ))
    """,
    countQuery = """
        SELECT COUNT(p) FROM PagoEntity p
        LEFT JOIN p.casa c
        WHERE p.tenantId = :tenantId
          AND (:casaId IS NULL OR p.casa.id = :casaId)
          AND (:estatusPago IS NULL OR p.estatusPago = :estatusPago)
          AND (:metodoPago IS NULL OR p.metodoPago = :metodoPago)
          AND (:tipoOperacion IS NULL OR p.tipoOperacion = :tipoOperacion)
          AND (CAST(:desde AS java.time.OffsetDateTime) IS NULL OR p.fechaOperacion >= :desde)
          AND (CAST(:hasta AS java.time.OffsetDateTime) IS NULL OR p.fechaOperacion <= :hasta)
          AND (CAST(:search AS String) IS NULL
               OR LOWER(p.folioTransaccion) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
               OR LOWER(c.numeroIdentificador) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
               OR (c.calleManzana IS NOT NULL AND LOWER(c.calleManzana) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR (p.referenciaBancaria IS NOT NULL AND LOWER(p.referenciaBancaria) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR (p.claveRastreoSpei IS NOT NULL AND LOWER(p.claveRastreoSpei) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR (p.bancoOrigen IS NOT NULL AND LOWER(p.bancoOrigen) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR (p.transaccionPasarelaId IS NOT NULL AND LOWER(p.transaccionPasarelaId) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR EXISTS (
                   SELECT 1 FROM PagoDetalleCargoEntity pd
                   JOIN pd.cargoCasa cc
                   WHERE pd.pago.id = p.id
                     AND pd.tenantId = p.tenantId
                     AND LOWER(cc.concepto) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
               ))
    """)
    Page<PagoEntity> findWithAdvancedFilters(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId,
            @Param("estatusPago") EstatusPago estatusPago,
            @Param("metodoPago") MetodoPago metodoPago,
            @Param("tipoOperacion") TipoOperacionPago tipoOperacion,
            @Param("desde") OffsetDateTime desde,
            @Param("hasta") OffsetDateTime hasta,
            @Param("search") String search,
            Pageable pageable
    );

    @Query("""
        SELECT new com.gotremi.modules.condominio.dto.PagoKpiResponseDTO(
            SUM(CASE WHEN p.estatusPago = com.gotremi.modules.condominio.enums.EstatusPago.APROBADO THEN p.montoTotal END),
            COUNT(CASE WHEN p.estatusPago = com.gotremi.modules.condominio.enums.EstatusPago.APROBADO THEN 1 END),
            SUM(CASE WHEN p.estatusPago = com.gotremi.modules.condominio.enums.EstatusPago.PENDIENTE_CONCILIACION THEN p.montoTotal END),
            COUNT(CASE WHEN p.estatusPago = com.gotremi.modules.condominio.enums.EstatusPago.PENDIENTE_CONCILIACION THEN 1 END),
            SUM(CASE WHEN p.estatusPago = com.gotremi.modules.condominio.enums.EstatusPago.APROBADO AND p.metodoPago = com.gotremi.modules.condominio.enums.MetodoPago.MERCADO_PAGO THEN p.montoTotal END),
            COUNT(CASE WHEN p.estatusPago = com.gotremi.modules.condominio.enums.EstatusPago.APROBADO AND p.metodoPago = com.gotremi.modules.condominio.enums.MetodoPago.MERCADO_PAGO THEN 1 END),
            SUM(CASE WHEN p.estatusPago = com.gotremi.modules.condominio.enums.EstatusPago.RECHAZADO THEN p.montoTotal END),
            COUNT(CASE WHEN p.estatusPago = com.gotremi.modules.condominio.enums.EstatusPago.RECHAZADO THEN 1 END),
            COUNT(p.id)
        )
        FROM PagoEntity p
        WHERE p.tenantId = :tenantId
          AND (:casaId IS NULL OR p.casa.id = :casaId)
          AND (CAST(:desde AS java.time.OffsetDateTime) IS NULL OR p.fechaOperacion >= :desde)
          AND (CAST(:hasta AS java.time.OffsetDateTime) IS NULL OR p.fechaOperacion <= :hasta)
    """)
    PagoKpiResponseDTO calcularKpisPagos(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId,
            @Param("desde") OffsetDateTime desde,
            @Param("hasta") OffsetDateTime hasta
    );

    @Query(value = """
        SELECT p FROM PagoEntity p
        LEFT JOIN FETCH p.casa c
        WHERE p.tenantId = :tenantId
          AND p.casa.id IN :casaIds
          AND (:estatusPago IS NULL OR p.estatusPago = :estatusPago)
          AND (CAST(:desde AS java.time.OffsetDateTime) IS NULL OR p.fechaOperacion >= :desde)
          AND (CAST(:hasta AS java.time.OffsetDateTime) IS NULL OR p.fechaOperacion <= :hasta)
          AND (CAST(:search AS String) IS NULL
               OR LOWER(p.folioTransaccion) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
               OR LOWER(c.numeroIdentificador) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
               OR (p.referenciaBancaria IS NOT NULL AND LOWER(p.referenciaBancaria) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR (p.claveRastreoSpei IS NOT NULL AND LOWER(p.claveRastreoSpei) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))))
    """,
    countQuery = """
        SELECT COUNT(p) FROM PagoEntity p
        LEFT JOIN p.casa c
        WHERE p.tenantId = :tenantId
          AND p.casa.id IN :casaIds
          AND (:estatusPago IS NULL OR p.estatusPago = :estatusPago)
          AND (CAST(:desde AS java.time.OffsetDateTime) IS NULL OR p.fechaOperacion >= :desde)
          AND (CAST(:hasta AS java.time.OffsetDateTime) IS NULL OR p.fechaOperacion <= :hasta)
          AND (CAST(:search AS String) IS NULL
               OR LOWER(p.folioTransaccion) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
               OR LOWER(c.numeroIdentificador) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
               OR (p.referenciaBancaria IS NOT NULL AND LOWER(p.referenciaBancaria) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
               OR (p.claveRastreoSpei IS NOT NULL AND LOWER(p.claveRastreoSpei) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))))
    """)
    Page<PagoEntity> findByTenantIdAndCasaIdInWithFilters(
            @Param("tenantId") String tenantId,
            @Param("casaIds") Collection<UUID> casaIds,
            @Param("estatusPago") EstatusPago estatusPago,
            @Param("desde") OffsetDateTime desde,
            @Param("hasta") OffsetDateTime hasta,
            @Param("search") String search,
            Pageable pageable
    );

    boolean existsByComprobanteUrl(String comprobanteUrl);

    @Query("""
        SELECT p FROM PagoEntity p
        WHERE p.comprobanteUrl IS NOT NULL
          AND p.comprobanteUrl <> ''
          AND p.estatusPago IN :estatusList
          AND COALESCE(p.fechaConciliacion, p.updatedAt, p.createdAt) < :fechaLimite
    """)
    List<PagoEntity> findPagosConciliadosConComprobanteAntiguos(
            @Param("estatusList") Collection<EstatusPago> estatusList,
            @Param("fechaLimite") OffsetDateTime fechaLimite
    );
}
