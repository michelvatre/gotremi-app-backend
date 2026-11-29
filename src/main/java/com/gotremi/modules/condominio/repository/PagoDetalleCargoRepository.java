package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.PagoDetalleCargoEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface PagoDetalleCargoRepository extends JpaRepository<PagoDetalleCargoEntity, UUID> {

    List<PagoDetalleCargoEntity> findByTenantIdAndPagoId(String tenantId, UUID pagoId);

    List<PagoDetalleCargoEntity> findByPagoId(UUID pagoId);

    @Query("""
        SELECT pd FROM PagoDetalleCargoEntity pd
        JOIN FETCH pd.pago p
        JOIN FETCH pd.cargoCasa c
        WHERE pd.tenantId = :tenantId
          AND pd.cargoCasa.id IN :cargoIds
          AND p.estatusPago = com.gotremi.modules.condominio.enums.EstatusPago.APROBADO
        ORDER BY p.fechaOperacion DESC, pd.createdAt DESC
    """)
    List<PagoDetalleCargoEntity> findDetallesPagosAprobadosPorCargos(
            @Param("tenantId") String tenantId,
            @Param("cargoIds") Collection<UUID> cargoIds
    );
}
