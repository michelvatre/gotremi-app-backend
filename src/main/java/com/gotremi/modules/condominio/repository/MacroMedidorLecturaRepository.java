package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.MacroMedidorLecturaEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MacroMedidorLecturaRepository extends JpaRepository<MacroMedidorLecturaEntity, UUID> {

    Optional<MacroMedidorLecturaEntity> findByTenantIdAndPeriodoAnioAndPeriodoMes(String tenantId, Integer periodoAnio, Integer periodoMes);

    Page<MacroMedidorLecturaEntity> findByTenantId(String tenantId, Pageable pageable);

    Optional<MacroMedidorLecturaEntity> findByTenantIdAndId(String tenantId, UUID id);

    @Query("SELECT m FROM MacroMedidorLecturaEntity m WHERE m.tenantId = :tenantId AND (m.periodoAnio < :anioLimite OR (m.periodoAnio = :anioLimite AND m.periodoMes <= :mesLimite)) AND (m.fotoMacroMedidorUrl IS NOT NULL OR m.fotoReciboOficialUrl IS NOT NULL)")
    List<MacroMedidorLecturaEntity> findLecturasAntiguasConFotos(@Param("tenantId") String tenantId, @Param("anioLimite") Integer anioLimite, @Param("mesLimite") Integer mesLimite);
}
