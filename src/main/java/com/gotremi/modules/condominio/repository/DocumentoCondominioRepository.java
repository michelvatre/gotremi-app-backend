package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.DocumentoCondominioEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface DocumentoCondominioRepository extends JpaRepository<DocumentoCondominioEntity, UUID> {

    Page<DocumentoCondominioEntity> findByTenantId(String tenantId, Pageable pageable);

    Page<DocumentoCondominioEntity> findByTenantIdAndEsPublicoResidentesTrue(String tenantId, Pageable pageable);

    Optional<DocumentoCondominioEntity> findByTenantIdAndId(String tenantId, UUID id);
}
