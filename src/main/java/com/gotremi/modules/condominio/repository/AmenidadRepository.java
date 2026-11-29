package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.AmenidadEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AmenidadRepository extends JpaRepository<AmenidadEntity, UUID> {

    List<AmenidadEntity> findByTenantIdAndActivoTrue(String tenantId);

    Page<AmenidadEntity> findByTenantId(String tenantId, Pageable pageable);

    Optional<AmenidadEntity> findByTenantIdAndId(String tenantId, UUID id);
}
