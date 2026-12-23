package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.SolicitudDispositivoEntity;
import com.gotremi.modules.condominio.enums.EstatusSolicitudDispositivo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface SolicitudDispositivoRepository extends JpaRepository<SolicitudDispositivoEntity, UUID>, JpaSpecificationExecutor<SolicitudDispositivoEntity> {

    Page<SolicitudDispositivoEntity> findByTenantId(String tenantId, Pageable pageable);

    Page<SolicitudDispositivoEntity> findByTenantIdAndCasaId(String tenantId, UUID casaId, Pageable pageable);

    Page<SolicitudDispositivoEntity> findByTenantIdAndUsuarioSolicitanteId(String tenantId, UUID usuarioSolicitanteId, Pageable pageable);

    Page<SolicitudDispositivoEntity> findByTenantIdAndEstatus(String tenantId, EstatusSolicitudDispositivo estatus, Pageable pageable);

    Optional<SolicitudDispositivoEntity> findByTenantIdAndId(String tenantId, UUID id);

    long countByTenantIdAndEstatus(String tenantId, EstatusSolicitudDispositivo estatus);
}
