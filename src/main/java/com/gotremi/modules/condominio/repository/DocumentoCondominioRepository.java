package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.DocumentoCondominioEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DocumentoCondominioRepository
    extends JpaRepository<DocumentoCondominioEntity, UUID>, JpaSpecificationExecutor<DocumentoCondominioEntity> {

  Page<DocumentoCondominioEntity> findByTenantId(String tenantId, Pageable pageable);

  Page<DocumentoCondominioEntity> findByTenantIdAndEsPublicoResidentesTrue(String tenantId, Pageable pageable);

  Optional<DocumentoCondominioEntity> findByTenantIdAndId(String tenantId, UUID id);

  @Query("""
          SELECT DISTINCT d.categoria FROM DocumentoCondominioEntity d
          WHERE d.tenantId = :tenantId
            AND (:soloPublicos = false OR d.esPublicoResidentes = true)
          ORDER BY d.categoria ASC
      """)
  List<String> findDistinctCategoriasByTenantId(
      @Param("tenantId") String tenantId,
      @Param("soloPublicos") boolean soloPublicos);

  List<DocumentoCondominioEntity> findTop5ByTenantIdAndEsPublicoResidentesTrueOrderByCreatedAtDesc(String tenantId);
}
