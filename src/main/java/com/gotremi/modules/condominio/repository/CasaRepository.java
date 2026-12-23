package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface CasaRepository extends JpaRepository<CasaEntity, UUID> {

    Optional<CasaEntity> findByTenantIdAndId(String tenantId, UUID id);

    boolean existsByTenantIdAndNumeroIdentificadorIgnoreCase(String tenantId, String numeroIdentificador);

    boolean existsByTenantIdAndNumeroIdentificadorIgnoreCaseAndIdNot(String tenantId, String numeroIdentificador, UUID id);

    Page<CasaEntity> findByTenantId(String tenantId, Pageable pageable);

    Page<CasaEntity> findByTenantIdAndEstatus(String tenantId, EstatusCasa estatus, Pageable pageable);

    @Query("""
        SELECT c FROM CasaEntity c
        WHERE c.tenantId = :tenantId
          AND (:estatus IS NULL OR c.estatus = :estatus)
          AND (CAST(:filtroTexto AS String) IS NULL
               OR LOWER(c.numeroIdentificador) LIKE LOWER(CONCAT('%', CAST(:filtroTexto AS String), '%'))
               OR LOWER(c.calleManzana) LIKE LOWER(CONCAT('%', CAST(:filtroTexto AS String), '%')))
    """)
    Page<CasaEntity> findWithFilters(
            @Param("tenantId") String tenantId,
            @Param("estatus") EstatusCasa estatus,
            @Param("filtroTexto") String filtroTexto,
            Pageable pageable
    );

    @Query("""
        SELECT c FROM CasaEntity c
        WHERE c.tenantId = :tenantId
          AND c.estatus = com.gotremi.modules.condominio.enums.EstatusCasa.ACTIVA
          AND c.esAreaComun = false
          AND (CAST(:filtroTexto AS String) IS NULL
               OR LOWER(c.numeroIdentificador) LIKE LOWER(CONCAT('%', CAST(:filtroTexto AS String), '%'))
               OR LOWER(c.calleManzana) LIKE LOWER(CONCAT('%', CAST(:filtroTexto AS String), '%')))
    """)
    Page<CasaEntity> findResidencialesDisponibles(
            @Param("tenantId") String tenantId,
            @Param("filtroTexto") String filtroTexto,
            Pageable pageable
    );

    long countByTenantIdAndEstatus(String tenantId, EstatusCasa estatus);

    java.util.List<CasaEntity> findByTenantIdAndEstatus(String tenantId, EstatusCasa estatus);

    java.util.List<CasaEntity> findByTenantIdAndEstatusOrderByNumeroIdentificadorAsc(String tenantId, EstatusCasa estatus);

    @Modifying(clearAutomatically = false, flushAutomatically = true)
    @Query(value = """
        UPDATE condominio.casas ca
        SET total_adeudo = COALESCE((
            SELECT SUM(c.monto_pendiente)
            FROM condominio.cargos_casa c
            WHERE c.tenant_id = ca.tenant_id
              AND c.casa_id = ca.id
              AND c.estatus IN ('PENDIENTE', 'PAGADO_PARCIAL', 'VENCIDO')
        ), 0),
        updated_at = CURRENT_TIMESTAMP
        WHERE ca.total_adeudo <> COALESCE((
            SELECT SUM(c.monto_pendiente)
            FROM condominio.cargos_casa c
            WHERE c.tenant_id = ca.tenant_id
              AND c.casa_id = ca.id
              AND c.estatus IN ('PENDIENTE', 'PAGADO_PARCIAL', 'VENCIDO')
        ), 0)
    """, nativeQuery = true)
    int reconciliarTotalAdeudoGlobal();

    @Modifying(clearAutomatically = false, flushAutomatically = true)
    @Query(value = """
        UPDATE condominio.casas ca
        SET total_adeudo = COALESCE((
            SELECT SUM(c.monto_pendiente)
            FROM condominio.cargos_casa c
            WHERE c.tenant_id = ca.tenant_id
              AND c.casa_id = ca.id
              AND c.estatus IN ('PENDIENTE', 'PAGADO_PARCIAL', 'VENCIDO')
        ), 0),
        updated_at = CURRENT_TIMESTAMP
        WHERE ca.tenant_id = :tenantId
          AND ca.total_adeudo <> COALESCE((
            SELECT SUM(c.monto_pendiente)
            FROM condominio.cargos_casa c
            WHERE c.tenant_id = ca.tenant_id
              AND c.casa_id = ca.id
              AND c.estatus IN ('PENDIENTE', 'PAGADO_PARCIAL', 'VENCIDO')
        ), 0)
    """, nativeQuery = true)
    int reconciliarTotalAdeudoPorTenant(@Param("tenantId") String tenantId);
}

