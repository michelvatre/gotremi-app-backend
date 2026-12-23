package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.AmenidadEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AmenidadRepository extends JpaRepository<AmenidadEntity, UUID>, JpaSpecificationExecutor<AmenidadEntity> {

    List<AmenidadEntity> findByTenantIdAndActivoTrue(String tenantId);

    Page<AmenidadEntity> findByTenantId(String tenantId, Pageable pageable);

    Optional<AmenidadEntity> findByTenantIdAndId(String tenantId, UUID id);

    boolean existsByTenantIdAndNombreIgnoreCase(String tenantId, String nombre);

    boolean existsByTenantIdAndNombreIgnoreCaseAndIdNot(String tenantId, String nombre, UUID id);
}
