package com.gotremi.core.storage.repository;

import com.gotremi.core.storage.entity.ArchivoEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import java.util.UUID;

public interface ArchivoRepository extends JpaRepository<ArchivoEntity, UUID> {

    @Query("SELECT a FROM ArchivoEntity a WHERE a.id = :id AND a.eliminado = false")
    Optional<ArchivoEntity> findActiveById(@Param("id") UUID id);

    @Query("SELECT a FROM ArchivoEntity a WHERE a.id = :id AND a.tenantId = :tenantId AND a.eliminado = false")
    Optional<ArchivoEntity> findActiveByIdAndTenant(@Param("id") UUID id, @Param("tenantId") String tenantId);

    @Query("SELECT a FROM ArchivoEntity a WHERE a.tenantId = :tenantId AND a.modulo = :modulo AND a.eliminado = false")
    Page<ArchivoEntity> findByTenantIdAndModulo(@Param("tenantId") String tenantId, @Param("modulo") String modulo, Pageable pageable);

    @Query("SELECT a FROM ArchivoEntity a WHERE a.storageKey = :storageKey AND a.eliminado = false")
    Optional<ArchivoEntity> findByStorageKey(@Param("storageKey") String storageKey);

    @Query("SELECT a FROM ArchivoEntity a WHERE a.urlPublica = :urlPublica AND a.eliminado = false")
    Optional<ArchivoEntity> findByUrlPublica(@Param("urlPublica") String urlPublica);

    @Query("""
        SELECT a FROM ArchivoEntity a
        WHERE a.modulo IN :modulos
          AND a.eliminado = false
          AND a.createdAt <= :limiteFecha
    """)
    java.util.List<ArchivoEntity> findCandidatosLimpieza(
            @Param("modulos") java.util.Collection<String> modulos,
            @Param("limiteFecha") java.time.OffsetDateTime limiteFecha
    );
}
