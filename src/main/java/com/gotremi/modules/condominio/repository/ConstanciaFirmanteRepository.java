package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.ConstanciaFirmanteEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConstanciaFirmanteRepository extends JpaRepository<ConstanciaFirmanteEntity, UUID> {

    List<ConstanciaFirmanteEntity> findByTenantIdAndActivoTrueOrderByEsPredeterminadoDescNombreCompletoAsc(String tenantId);

    List<ConstanciaFirmanteEntity> findByTenantIdOrderByActivoDescEsPredeterminadoDescNombreCompletoAsc(String tenantId);

    Optional<ConstanciaFirmanteEntity> findByTenantIdAndId(String tenantId, UUID id);

    @Modifying
    @Query("UPDATE ConstanciaFirmanteEntity f SET f.esPredeterminado = false WHERE f.tenantId = :tenantId AND (:excluirId IS NULL OR f.id <> :excluirId)")
    void desmarcarPredeterminados(@Param("tenantId") String tenantId, @Param("excluirId") UUID excluirId);
}
