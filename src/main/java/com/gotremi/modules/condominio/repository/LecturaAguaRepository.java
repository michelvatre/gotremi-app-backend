package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.LecturaAguaEntity;
import com.gotremi.modules.condominio.enums.EstatusLecturaAgua;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LecturaAguaRepository extends JpaRepository<LecturaAguaEntity, UUID> {

    Optional<LecturaAguaEntity> findByTenantIdAndCasaIdAndPeriodoAnioAndPeriodoMes(String tenantId, UUID casaId, Integer periodoAnio, Integer periodoMes);

    Page<LecturaAguaEntity> findByTenantIdAndCasaId(String tenantId, UUID casaId, Pageable pageable);

    Page<LecturaAguaEntity> findByTenantIdAndPeriodoAnioAndPeriodoMes(String tenantId, Integer periodoAnio, Integer periodoMes, Pageable pageable);

    Page<LecturaAguaEntity> findByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(String tenantId, Integer periodoAnio, Integer periodoMes, EstatusLecturaAgua estatus, Pageable pageable);

    List<LecturaAguaEntity> findByTenantIdAndPeriodoAnioAndPeriodoMes(String tenantId, Integer periodoAnio, Integer periodoMes);

    List<LecturaAguaEntity> findByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(String tenantId, Integer periodoAnio, Integer periodoMes, EstatusLecturaAgua estatus);

    long countByTenantIdAndPeriodoAnioAndPeriodoMes(String tenantId, Integer periodoAnio, Integer periodoMes);

    long countByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(String tenantId, Integer periodoAnio, Integer periodoMes, EstatusLecturaAgua estatus);

    Optional<LecturaAguaEntity> findByTenantIdAndId(String tenantId, UUID id);

    @Query("SELECT COALESCE(SUM(l.consumoM3), 0) FROM LecturaAguaEntity l WHERE l.tenantId = :tenantId AND l.periodoAnio = :anio AND l.periodoMes = :mes")
    BigDecimal sumConsumoM3PorPeriodo(@Param("tenantId") String tenantId, @Param("anio") Integer anio, @Param("mes") Integer mes);

    @Query("SELECT COALESCE(SUM(l.montoTotal), 0) FROM LecturaAguaEntity l WHERE l.tenantId = :tenantId AND l.periodoAnio = :anio AND l.periodoMes = :mes")
    BigDecimal sumMontoTotalPorPeriodo(@Param("tenantId") String tenantId, @Param("anio") Integer anio, @Param("mes") Integer mes);

    List<LecturaAguaEntity> findByTenantIdAndCasaIdOrderByPeriodoAnioDescPeriodoMesDesc(String tenantId, UUID casaId, Pageable pageable);

    @Query("SELECT l FROM LecturaAguaEntity l WHERE l.tenantId = :tenantId AND (l.periodoAnio < :anioLimite OR (l.periodoAnio = :anioLimite AND l.periodoMes <= :mesLimite)) AND (l.fotoMedidorUrl IS NOT NULL)")
    List<LecturaAguaEntity> findLecturasAntiguasConFotos(@Param("tenantId") String tenantId, @Param("anioLimite") Integer anioLimite, @Param("mesLimite") Integer mesLimite);
}
