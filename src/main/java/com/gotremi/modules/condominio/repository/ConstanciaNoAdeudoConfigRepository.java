package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.ConstanciaNoAdeudoConfigEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ConstanciaNoAdeudoConfigRepository extends JpaRepository<ConstanciaNoAdeudoConfigEntity, UUID> {

    Optional<ConstanciaNoAdeudoConfigEntity> findByTenantId(String tenantId);
}
