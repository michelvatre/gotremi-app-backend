package com.gotremi.core.storage.repository;

import com.gotremi.core.storage.entity.BitacoraAuditoriaEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface BitacoraAuditoriaRepository extends JpaRepository<BitacoraAuditoriaEntity, UUID> {

    Page<BitacoraAuditoriaEntity> findByTenantIdOrderByCreatedAtDesc(String tenantId, Pageable pageable);

    Page<BitacoraAuditoriaEntity> findByTenantIdAndModuloOrderByCreatedAtDesc(String tenantId, String modulo, Pageable pageable);
}
