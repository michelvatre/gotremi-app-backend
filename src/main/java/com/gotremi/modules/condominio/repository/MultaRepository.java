package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.MultaEntity;
import com.gotremi.modules.condominio.enums.EstatusMulta;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MultaRepository extends JpaRepository<MultaEntity, UUID>, JpaSpecificationExecutor<MultaEntity> {

    Page<MultaEntity> findByTenantId(String tenantId, Pageable pageable);

    Page<MultaEntity> findByTenantIdAndCasaId(String tenantId, UUID casaId, Pageable pageable);

    Optional<MultaEntity> findByTenantIdAndId(String tenantId, UUID id);

    @Query("""
        SELECT m FROM MultaEntity m
        WHERE m.tenantId = :tenantId
          AND (:casaId IS NULL OR m.casa.id = :casaId)
          AND (:estatus IS NULL OR m.estatus = :estatus)
          AND (CAST(:categoriaMulta AS String) IS NULL OR LOWER(m.categoriaMulta) = LOWER(CAST(:categoriaMulta AS String)))
    """)
    Page<MultaEntity> findConFiltros(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId,
            @Param("estatus") EstatusMulta estatus,
            @Param("categoriaMulta") String categoriaMulta,
            Pageable pageable
    );

    long countByTenantIdAndEstatus(String tenantId, EstatusMulta estatus);

    boolean existsByEvidenciaImagenUrl(String evidenciaImagenUrl);

    boolean existsByEvidenciaDocumentoUrl(String evidenciaDocumentoUrl);

    @Query("""
        SELECT m FROM MultaEntity m
        LEFT JOIN CargoCasaEntity c ON c.id = m.cargoCasaId
        WHERE m.estatus IN :estatusList
          AND ((m.evidenciaImagenUrl IS NOT NULL AND m.evidenciaImagenUrl <> '')
               OR (m.evidenciaDocumentoUrl IS NOT NULL AND m.evidenciaDocumentoUrl <> ''))
          AND COALESCE(c.fechaPagoCompleto, m.fechaCancelacion, m.updatedAt, m.createdAt) < :fechaLimite
    """)
    List<MultaEntity> findMultasResueltasConEvidenciaAntiguas(
            @Param("estatusList") Collection<EstatusMulta> estatusList,
            @Param("fechaLimite") OffsetDateTime fechaLimite
    );
}
