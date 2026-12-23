package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.InventarioDispositivoEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InventarioDispositivoRepository extends JpaRepository<InventarioDispositivoEntity, UUID> {

    List<InventarioDispositivoEntity> findByTenantId(String tenantId);

    Optional<InventarioDispositivoEntity> findByTenantIdAndConceptoId(String tenantId, UUID conceptoId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM InventarioDispositivoEntity i WHERE i.tenantId = :tenantId AND i.conceptoId = :conceptoId")
    Optional<InventarioDispositivoEntity> findByTenantIdAndConceptoIdForUpdate(
            @Param("tenantId") String tenantId,
            @Param("conceptoId") UUID conceptoId);
}
