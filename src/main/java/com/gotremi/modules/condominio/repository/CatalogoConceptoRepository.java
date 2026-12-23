package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.CatalogoConceptoEntity;
import com.gotremi.modules.condominio.enums.FrecuenciaConcepto;
import com.gotremi.modules.condominio.enums.TipoCargo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CatalogoConceptoRepository extends JpaRepository<CatalogoConceptoEntity, UUID> {

    Optional<CatalogoConceptoEntity> findByTenantIdAndId(String tenantId, UUID id);

    Optional<CatalogoConceptoEntity> findByTenantIdAndClave(String tenantId, String clave);

    boolean existsByTenantIdAndClave(String tenantId, String clave);

    boolean existsByTenantIdAndClaveAndIdNot(String tenantId, String clave, UUID id);

    List<CatalogoConceptoEntity> findByTenantIdAndPermiteSolicitudResidenteTrueAndActivoTrueOrderByNombreAsc(String tenantId);

    List<CatalogoConceptoEntity> findByTenantIdAndActivoTrueOrderByNombreAsc(String tenantId);

    List<CatalogoConceptoEntity> findByTenantIdAndRequiereInventarioTrueAndActivoTrueOrderByNombreAsc(String tenantId);

    List<CatalogoConceptoEntity> findByActivoTrueAndEsRecurrenteTrue();

    List<CatalogoConceptoEntity> findByTenantIdAndActivoTrueAndEsRecurrenteTrue(String tenantId);

    @Query("""
        SELECT c FROM CatalogoConceptoEntity c
        WHERE c.tenantId = :tenantId
          AND c.permiteSolicitudResidente = true
          AND c.activo = true
          AND (:tipoCargo IS NULL OR c.tipoCargo = :tipoCargo)
          AND (CAST(:search AS String) IS NULL
               OR LOWER(c.nombre) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
               OR LOWER(c.clave) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
               OR (c.descripcion IS NOT NULL AND LOWER(c.descripcion) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))))
        ORDER BY c.nombre ASC
    """)
    Page<CatalogoConceptoEntity> findDisponiblesResidente(
            @Param("tenantId") String tenantId,
            @Param("tipoCargo") TipoCargo tipoCargo,
            @Param("search") String search,
            Pageable pageable
    );

    @Query("""
        SELECT c FROM CatalogoConceptoEntity c
        WHERE c.tenantId = :tenantId
          AND (:activo IS NULL OR c.activo = :activo)
          AND (:tipoCargo IS NULL OR c.tipoCargo = :tipoCargo)
          AND (:frecuencia IS NULL OR c.frecuencia = :frecuencia)
          AND (:permiteSolicitudResidente IS NULL OR c.permiteSolicitudResidente = :permiteSolicitudResidente)
          AND (CAST(:search AS String) IS NULL
               OR LOWER(c.nombre) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
               OR LOWER(c.clave) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
        ORDER BY c.nombre ASC
    """)
    Page<CatalogoConceptoEntity> findWithFilters(
            @Param("tenantId") String tenantId,
            @Param("activo") Boolean activo,
            @Param("tipoCargo") TipoCargo tipoCargo,
            @Param("frecuencia") FrecuenciaConcepto frecuencia,
            @Param("permiteSolicitudResidente") Boolean permiteSolicitudResidente,
            @Param("search") String search,
            Pageable pageable
    );
}
