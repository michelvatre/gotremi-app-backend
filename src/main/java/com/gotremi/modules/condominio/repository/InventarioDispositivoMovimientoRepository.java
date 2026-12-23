package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.InventarioDispositivoMovimientoEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface InventarioDispositivoMovimientoRepository
        extends JpaRepository<InventarioDispositivoMovimientoEntity, UUID>,
        JpaSpecificationExecutor<InventarioDispositivoMovimientoEntity> {
}
