package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.TarifaAguaConfigEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TarifaAguaConfigRepository extends JpaRepository<TarifaAguaConfigEntity, UUID> {

    Optional<TarifaAguaConfigEntity> findByTenantIdAndActivoTrue(String tenantId);

    List<TarifaAguaConfigEntity> findByTenantId(String tenantId);

    Optional<TarifaAguaConfigEntity> findByTenantIdAndId(String tenantId, UUID id);
}
