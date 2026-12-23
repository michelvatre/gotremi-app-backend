package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.dto.CargoKpiResponseDTO;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.TipoCargo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CargoCasaRepository extends JpaRepository<CargoCasaEntity, UUID> {

    @Query("""
        SELECT c FROM CargoCasaEntity c
        JOIN FETCH c.casa ca
        LEFT JOIN FETCH c.catalogoConcepto cc
        WHERE c.tenantId = :tenantId
          AND c.id = :id
    """)
    Optional<CargoCasaEntity> findByTenantIdAndId(@Param("tenantId") String tenantId, @Param("id") UUID id);

    Optional<CargoCasaEntity> findByTenantIdAndTipoCargoAndIdReferencia(String tenantId, TipoCargo tipoCargo, UUID idReferencia);

    List<CargoCasaEntity> findByTenantIdAndTipoCargoAndIdReferenciaIn(String tenantId, TipoCargo tipoCargo, Collection<UUID> idReferencias);

    List<CargoCasaEntity> findTop5ByTenantIdAndCasaIdOrderByCreatedAtDesc(String tenantId, UUID casaId);

    @Query(
        value = """
            SELECT c FROM CargoCasaEntity c
            JOIN FETCH c.casa ca
            LEFT JOIN FETCH c.catalogoConcepto cc
            WHERE c.tenantId = :tenantId
              AND (:casaId IS NULL OR c.casa.id = :casaId)
              AND (:estatus IS NULL OR c.estatus = :estatus)
              AND (:tipoCargo IS NULL OR c.tipoCargo = :tipoCargo)
              AND (:periodoAnio IS NULL OR c.periodoAnio = :periodoAnio)
              AND (:periodoMes IS NULL OR c.periodoMes = :periodoMes)
        """,
        countQuery = """
            SELECT COUNT(c) FROM CargoCasaEntity c
            WHERE c.tenantId = :tenantId
              AND (:casaId IS NULL OR c.casa.id = :casaId)
              AND (:estatus IS NULL OR c.estatus = :estatus)
              AND (:tipoCargo IS NULL OR c.tipoCargo = :tipoCargo)
              AND (:periodoAnio IS NULL OR c.periodoAnio = :periodoAnio)
              AND (:periodoMes IS NULL OR c.periodoMes = :periodoMes)
        """
    )
    Page<CargoCasaEntity> findWithFilters(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId,
            @Param("estatus") EstatusCargo estatus,
            @Param("tipoCargo") TipoCargo tipoCargo,
            @Param("periodoAnio") Integer periodoAnio,
            @Param("periodoMes") Integer periodoMes,
            Pageable pageable
    );

    @Query(
        value = """
            SELECT c FROM CargoCasaEntity c
            JOIN FETCH c.casa ca
            LEFT JOIN FETCH c.catalogoConcepto cc
            WHERE c.tenantId = :tenantId
              AND (:casaId IS NULL OR c.casa.id = :casaId)
              AND (:estatus IS NULL OR c.estatus = :estatus)
              AND (:tipoCargo IS NULL OR c.tipoCargo = :tipoCargo)
              AND (:periodoAnio IS NULL OR c.periodoAnio = :periodoAnio)
              AND (:periodoMes IS NULL OR c.periodoMes = :periodoMes)
              AND (LOWER(c.concepto) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(ca.numeroIdentificador) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR EXISTS (
                       SELECT 1 FROM PagoDetalleCargoEntity pd
                       JOIN pd.pago p
                       WHERE pd.cargoCasa.id = c.id
                         AND pd.tenantId = c.tenantId
                         AND LOWER(p.folioTransaccion) LIKE LOWER(CONCAT('%', :search, '%'))
                   ))
        """,
        countQuery = """
            SELECT COUNT(c) FROM CargoCasaEntity c
            JOIN c.casa ca
            WHERE c.tenantId = :tenantId
              AND (:casaId IS NULL OR c.casa.id = :casaId)
              AND (:estatus IS NULL OR c.estatus = :estatus)
              AND (:tipoCargo IS NULL OR c.tipoCargo = :tipoCargo)
              AND (:periodoAnio IS NULL OR c.periodoAnio = :periodoAnio)
              AND (:periodoMes IS NULL OR c.periodoMes = :periodoMes)
              AND (LOWER(c.concepto) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(ca.numeroIdentificador) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR EXISTS (
                       SELECT 1 FROM PagoDetalleCargoEntity pd
                       JOIN pd.pago p
                       WHERE pd.cargoCasa.id = c.id
                         AND pd.tenantId = c.tenantId
                         AND LOWER(p.folioTransaccion) LIKE LOWER(CONCAT('%', :search, '%'))
                   ))
        """
    )
    Page<CargoCasaEntity> findWithFiltersAndSearch(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId,
            @Param("estatus") EstatusCargo estatus,
            @Param("tipoCargo") TipoCargo tipoCargo,
            @Param("periodoAnio") Integer periodoAnio,
            @Param("periodoMes") Integer periodoMes,
            @Param("search") String search,
            Pageable pageable
    );

    @Query("""
        SELECT c FROM CargoCasaEntity c
        JOIN FETCH c.casa ca
        LEFT JOIN FETCH c.catalogoConcepto cc
        WHERE c.tenantId = :tenantId
          AND c.casa.id = :casaId
          AND c.estatus IN :estatuses
        ORDER BY c.fechaVencimiento ASC, c.createdAt ASC
    """)
    List<CargoCasaEntity> findCargosPendientesPorCasaOrdenados(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId,
            @Param("estatuses") Collection<EstatusCargo> estatuses
    );

    @Query(
        value = """
            SELECT c FROM CargoCasaEntity c
            JOIN FETCH c.casa ca
            LEFT JOIN FETCH c.catalogoConcepto cc
            WHERE c.tenantId = :tenantId
              AND c.casa.id = :casaId
              AND c.estatus IN :estatuses
              AND (:tipoCargo IS NULL OR c.tipoCargo = :tipoCargo)
              AND (:periodoAnio IS NULL OR c.periodoAnio = :periodoAnio)
              AND (:periodoMes IS NULL OR c.periodoMes = :periodoMes)
              AND (CAST(:search AS String) IS NULL
                   OR LOWER(c.concepto) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
                   OR (cc IS NOT NULL AND LOWER(cc.nombre) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
                   OR (cc IS NOT NULL AND LOWER(cc.clave) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
                   OR EXISTS (
                       SELECT 1 FROM PagoDetalleCargoEntity pd
                       JOIN pd.pago p
                       WHERE pd.cargoCasa.id = c.id
                         AND pd.tenantId = c.tenantId
                         AND LOWER(p.folioTransaccion) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
                   ))
        """,
        countQuery = """
            SELECT COUNT(c) FROM CargoCasaEntity c
            LEFT JOIN c.catalogoConcepto cc
            WHERE c.tenantId = :tenantId
              AND c.casa.id = :casaId
              AND c.estatus IN :estatuses
              AND (:tipoCargo IS NULL OR c.tipoCargo = :tipoCargo)
              AND (:periodoAnio IS NULL OR c.periodoAnio = :periodoAnio)
              AND (:periodoMes IS NULL OR c.periodoMes = :periodoMes)
              AND (CAST(:search AS String) IS NULL
                   OR LOWER(c.concepto) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
                   OR (cc IS NOT NULL AND LOWER(cc.nombre) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
                   OR (cc IS NOT NULL AND LOWER(cc.clave) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
                   OR EXISTS (
                       SELECT 1 FROM PagoDetalleCargoEntity pd
                       JOIN pd.pago p
                       WHERE pd.cargoCasa.id = c.id
                         AND pd.tenantId = c.tenantId
                         AND LOWER(p.folioTransaccion) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
                   ))
        """
    )
    Page<CargoCasaEntity> findCargosEstadoCuentaConFiltros(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId,
            @Param("estatuses") Collection<EstatusCargo> estatuses,
            @Param("tipoCargo") TipoCargo tipoCargo,
            @Param("periodoAnio") Integer periodoAnio,
            @Param("periodoMes") Integer periodoMes,
            @Param("search") String search,
            Pageable pageable
    );

    @Query("""
        SELECT c FROM CargoCasaEntity c
        JOIN FETCH c.casa ca
        WHERE c.tenantId = :tenantId
          AND c.casa.id = :casaId
          AND c.estatus IN ('PAGADO', 'PAGADO_PARCIAL')
          AND c.montoPagado > 0
        ORDER BY c.updatedAt DESC, c.createdAt DESC
    """)
    List<CargoCasaEntity> findCargosPagadosParaReversa(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId
    );

    @Query("""
        SELECT c FROM CargoCasaEntity c
        JOIN FETCH c.casa ca
        WHERE c.tenantId = :tenantId
          AND c.estatus IN :estatuses
          AND c.fechaVencimiento < :fechaLimite
    """)
    List<CargoCasaEntity> findCargosVencidosParaMorosidad(
            @Param("tenantId") String tenantId,
            @Param("estatuses") Collection<EstatusCargo> estatuses,
            @Param("fechaLimite") LocalDate fechaLimite
    );

    @Query("""
        SELECT c FROM CargoCasaEntity c
        JOIN FETCH c.casa ca
        WHERE c.estatus IN :estatuses
          AND c.fechaVencimiento < :fechaLimite
    """)
    List<CargoCasaEntity> findAllCargosVencidosParaMorosidad(
            @Param("estatuses") Collection<EstatusCargo> estatuses,
            @Param("fechaLimite") LocalDate fechaLimite
    );

    @Query("""
        SELECT COALESCE(SUM(c.montoPendiente), 0) FROM CargoCasaEntity c
        WHERE c.tenantId = :tenantId
          AND c.casa.id = :casaId
          AND c.estatus IN :estatuses
    """)
    BigDecimal sumMontoPendientePorCasa(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId,
            @Param("estatuses") Collection<EstatusCargo> estatuses
    );

    @Query("""
        SELECT ca.id, COALESCE(SUM(c.montoPendiente), 0)
        FROM CasaEntity ca
        LEFT JOIN CargoCasaEntity c
               ON c.casa.id = ca.id
              AND c.tenantId = ca.tenantId
              AND c.estatus IN :estatuses
        WHERE ca.tenantId = :tenantId
          AND ca.id IN :casaIds
        GROUP BY ca.id
    """)
    List<Object[]> calcularTotalAdeudoPorCasas(
            @Param("tenantId") String tenantId,
            @Param("casaIds") Collection<UUID> casaIds,
            @Param("estatuses") Collection<EstatusCargo> estatuses
    );

    boolean existsByTenantIdAndCasaIdAndTipoCargoAndPeriodoAnioAndPeriodoMesAndEstatusNot(
            String tenantId, UUID casaId, TipoCargo tipoCargo, Integer periodoAnio, Integer periodoMes, EstatusCargo estatus
    );

    @Query("""
        SELECT c FROM CargoCasaEntity c
        JOIN FETCH c.casa ca
        WHERE c.tenantId = :tenantId
          AND c.casa.id = :casaId
          AND (:periodoAnio IS NULL OR c.periodoAnio = :periodoAnio)
          AND (:periodoMes IS NULL OR c.periodoMes = :periodoMes)
        ORDER BY c.fechaEmision ASC, c.createdAt ASC
    """)
    List<CargoCasaEntity> findCargosPorCasaYPeriodo(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId,
            @Param("periodoAnio") Integer periodoAnio,
            @Param("periodoMes") Integer periodoMes
    );

    @Query("""
        SELECT COALESCE(SUM(c.montoPendiente), 0) FROM CargoCasaEntity c
        WHERE c.tenantId = :tenantId
          AND c.estatus = :estatus
    """)
    BigDecimal sumMontoPendientePorTenantAndEstatus(
            @Param("tenantId") String tenantId,
            @Param("estatus") EstatusCargo estatus
    );

    @Query("""
        SELECT new com.gotremi.modules.condominio.dto.CargoKpiResponseDTO(
            SUM(c.montoTotal),
            SUM(CASE WHEN c.estatus IN (com.gotremi.modules.condominio.enums.EstatusCargo.PENDIENTE, com.gotremi.modules.condominio.enums.EstatusCargo.PAGADO_PARCIAL) AND c.fechaVencimiento >= :hoy THEN c.montoPendiente END),
            SUM(CASE WHEN c.estatus = com.gotremi.modules.condominio.enums.EstatusCargo.VENCIDO OR (c.estatus IN (com.gotremi.modules.condominio.enums.EstatusCargo.PENDIENTE, com.gotremi.modules.condominio.enums.EstatusCargo.PAGADO_PARCIAL) AND c.fechaVencimiento < :hoy) THEN c.montoPendiente END),
            SUM(c.montoPagado),
            COUNT(c.id),
            COUNT(CASE WHEN c.estatus IN (com.gotremi.modules.condominio.enums.EstatusCargo.PENDIENTE, com.gotremi.modules.condominio.enums.EstatusCargo.PAGADO_PARCIAL) AND c.fechaVencimiento >= :hoy THEN 1 END),
            COUNT(CASE WHEN c.estatus = com.gotremi.modules.condominio.enums.EstatusCargo.VENCIDO OR (c.estatus IN (com.gotremi.modules.condominio.enums.EstatusCargo.PENDIENTE, com.gotremi.modules.condominio.enums.EstatusCargo.PAGADO_PARCIAL) AND c.fechaVencimiento < :hoy) THEN 1 END),
            COUNT(CASE WHEN c.estatus = com.gotremi.modules.condominio.enums.EstatusCargo.PAGADO THEN 1 END)
        )
        FROM CargoCasaEntity c
        WHERE c.tenantId = :tenantId
          AND c.estatus <> com.gotremi.modules.condominio.enums.EstatusCargo.CANCELADO
          AND (:casaId IS NULL OR c.casa.id = :casaId)
          AND (:tipoCargo IS NULL OR c.tipoCargo = :tipoCargo)
          AND (:periodoAnio IS NULL OR c.periodoAnio = :periodoAnio)
          AND (:periodoMes IS NULL OR c.periodoMes = :periodoMes)
    """)
    CargoKpiResponseDTO calcularKpisCargos(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId,
            @Param("tipoCargo") TipoCargo tipoCargo,
            @Param("periodoAnio") Integer periodoAnio,
            @Param("periodoMes") Integer periodoMes,
            @Param("hoy") LocalDate hoy
    );

    boolean existsByEvidenciaUrl(String evidenciaUrl);

    @Query("""
        SELECT c FROM CargoCasaEntity c
        WHERE c.estatus = com.gotremi.modules.condominio.enums.EstatusCargo.PAGADO
          AND c.evidenciaUrl IS NOT NULL
          AND c.fechaPagoCompleto IS NOT NULL
          AND c.fechaPagoCompleto <= :limiteFecha
    """)
    List<CargoCasaEntity> findCargosPagadosConEvidenciaAntiguos(@Param("limiteFecha") OffsetDateTime limiteFecha);

    List<CargoCasaEntity> findByTenantIdAndPeriodoAnioAndEstatusNot(
            String tenantId, Integer periodoAnio, EstatusCargo estatusExcluido);

    List<CargoCasaEntity> findByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatusNot(
            String tenantId, Integer periodoAnio, Integer periodoMes, EstatusCargo estatusExcluido);
}
