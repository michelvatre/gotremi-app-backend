package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.AccesoDispositivoEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface AccesoDispositivoRepository extends JpaRepository<AccesoDispositivoEntity, UUID>, JpaSpecificationExecutor<AccesoDispositivoEntity> {

    Page<AccesoDispositivoEntity> findByTenantId(String tenantId, Pageable pageable);

    Page<AccesoDispositivoEntity> findByTenantIdAndCasaId(String tenantId, UUID casaId, Pageable pageable);

    Optional<AccesoDispositivoEntity> findByTenantIdAndNumeroSerieCodigo(String tenantId, String numeroSerieCodigo);

    Optional<AccesoDispositivoEntity> findByTenantIdAndNumeroSerieCodigoIgnoreCase(String tenantId, String numeroSerieCodigo);

    Optional<AccesoDispositivoEntity> findByTenantIdAndId(String tenantId, UUID id);

    java.util.List<AccesoDispositivoEntity> findByTenantIdAndCasaId(String tenantId, UUID casaId);
}
