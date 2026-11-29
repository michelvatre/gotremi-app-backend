package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.ReglaMorosidadEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface ReglaMorosidadRepository extends JpaRepository<ReglaMorosidadEntity, UUID> {

    @Query("""
        SELECT r FROM ReglaMorosidadEntity r
        LEFT JOIN FETCH r.casa
        WHERE r.tenantId = :tenantId
          AND r.id = :id
    """)
    Optional<ReglaMorosidadEntity> findByTenantIdAndId(
            @Param("tenantId") String tenantId,
            @Param("id") UUID id
    );

    @Query("""
        SELECT r FROM ReglaMorosidadEntity r
        JOIN FETCH r.casa
        WHERE r.tenantId = :tenantId
          AND r.casa.id = :casaId
          AND r.activo = true
    """)
    Optional<ReglaMorosidadEntity> findReglaPorCasa(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId
    );

    @Query("""
        SELECT r FROM ReglaMorosidadEntity r
        WHERE r.tenantId = :tenantId
          AND r.casa IS NULL
          AND r.activo = true
    """)
    Optional<ReglaMorosidadEntity> findReglaGlobalTenant(@Param("tenantId") String tenantId);

    @Query(
        value = """
            SELECT r FROM ReglaMorosidadEntity r
            LEFT JOIN FETCH r.casa
            WHERE r.tenantId = :tenantId
        """,
        countQuery = """
            SELECT COUNT(r) FROM ReglaMorosidadEntity r
            WHERE r.tenantId = :tenantId
        """
    )
    Page<ReglaMorosidadEntity> findByTenantId(@Param("tenantId") String tenantId, Pageable pageable);
}
