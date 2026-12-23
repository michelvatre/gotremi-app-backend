package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.ConstanciaNoAdeudoEntity;
import com.gotremi.modules.condominio.enums.EstatusConstanciaNoAdeudo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface ConstanciaNoAdeudoRepository
        extends JpaRepository<ConstanciaNoAdeudoEntity, UUID>, JpaSpecificationExecutor<ConstanciaNoAdeudoEntity> {

    Optional<ConstanciaNoAdeudoEntity> findByTenantIdAndId(String tenantId, UUID id);

    Optional<ConstanciaNoAdeudoEntity> findByFolio(String folio);

    boolean existsByTenantIdAndCasaIdAndEstatusIn(
            String tenantId,
            UUID casaId,
            Collection<EstatusConstanciaNoAdeudo> estatuses);

    boolean existsByTenantIdAndCasaIdAndEstatusAndFechaCorteGreaterThanEqual(
            String tenantId,
            UUID casaId,
            EstatusConstanciaNoAdeudo estatus,
            LocalDate fechaReferencia);

    long countByTenantIdAndFechaEmisionBetween(String tenantId, LocalDate inicio, LocalDate fin);

    Optional<ConstanciaNoAdeudoEntity> findByCargoCasaId(UUID cargoCasaId);

    long countByTenantIdAndEstatus(String tenantId, EstatusConstanciaNoAdeudo estatus);

    Optional<ConstanciaNoAdeudoEntity> findFirstByTenantIdAndCasaIdAndEstatusAndFechaCorteGreaterThanEqualOrderByFechaEmisionDesc(
            String tenantId,
            UUID casaId,
            EstatusConstanciaNoAdeudo estatus,
            LocalDate fechaReferencia);
}
