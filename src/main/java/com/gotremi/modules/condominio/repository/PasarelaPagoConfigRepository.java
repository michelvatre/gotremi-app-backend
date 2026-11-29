package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.PasarelaPagoConfigEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PasarelaPagoConfigRepository extends JpaRepository<PasarelaPagoConfigEntity, UUID> {

    Optional<PasarelaPagoConfigEntity> findByTenantIdAndProveedor(String tenantId, String proveedor);

    Optional<PasarelaPagoConfigEntity> findByTenantIdAndProveedorIgnoreCase(String tenantId, String proveedor);

    Optional<PasarelaPagoConfigEntity> findByTenantIdAndEsPredeterminadaTrue(String tenantId);

    Optional<PasarelaPagoConfigEntity> findByTenantIdAndEsPredeterminadaTrueAndActivoTrue(String tenantId);

    List<PasarelaPagoConfigEntity> findByTenantIdAndActivoTrue(String tenantId);

    List<PasarelaPagoConfigEntity> findByTenantId(String tenantId);

    Optional<PasarelaPagoConfigEntity> findByTenantIdAndId(String tenantId, UUID id);

    Page<PasarelaPagoConfigEntity> findByTenantId(String tenantId, Pageable pageable);

    Page<PasarelaPagoConfigEntity> findByTenantIdAndActivo(String tenantId, Boolean activo, Pageable pageable);

    Page<PasarelaPagoConfigEntity> findByTenantIdAndProveedorIgnoreCase(String tenantId, String proveedor, Pageable pageable);

    Page<PasarelaPagoConfigEntity> findByTenantIdAndProveedorIgnoreCaseAndActivo(String tenantId, String proveedor, Boolean activo, Pageable pageable);

    boolean existsByTenantIdAndProveedorIgnoreCase(String tenantId, String proveedor);

    long countByTenantId(String tenantId);

    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query("UPDATE PasarelaPagoConfigEntity p SET p.esPredeterminada = false, p.updatedBy = :usuarioId, p.updatedAt = :now WHERE p.tenantId = :tenantId AND p.esPredeterminada = true AND p.id <> :targetId")
    int desmarcarPredeterminadasPrevias(@Param("tenantId") String tenantId, @Param("targetId") UUID targetId, @Param("usuarioId") UUID usuarioId, @Param("now") OffsetDateTime now);

    @Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query("UPDATE PasarelaPagoConfigEntity p SET p.esPredeterminada = false, p.updatedBy = :usuarioId, p.updatedAt = :now WHERE p.tenantId = :tenantId AND p.esPredeterminada = true")
    int desmarcarTodasPredeterminadas(@Param("tenantId") String tenantId, @Param("usuarioId") UUID usuarioId, @Param("now") OffsetDateTime now);
}
