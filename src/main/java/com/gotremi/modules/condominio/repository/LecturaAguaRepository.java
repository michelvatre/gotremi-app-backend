package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.LecturaAguaEntity;
import com.gotremi.modules.condominio.enums.EstatusLecturaAgua;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LecturaAguaRepository extends JpaRepository<LecturaAguaEntity, UUID>, JpaSpecificationExecutor<LecturaAguaEntity> {

    Optional<LecturaAguaEntity> findByTenantIdAndCasaIdAndPeriodoAnioAndPeriodoMes(String tenantId, UUID casaId, Integer periodoAnio, Integer periodoMes);

    Page<LecturaAguaEntity> findByTenantIdAndCasaId(String tenantId, UUID casaId, Pageable pageable);

    Page<LecturaAguaEntity> findByTenantIdAndPeriodoAnioAndPeriodoMes(String tenantId, Integer periodoAnio, Integer periodoMes, Pageable pageable);

    Page<LecturaAguaEntity> findByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(String tenantId, Integer periodoAnio, Integer periodoMes, EstatusLecturaAgua estatus, Pageable pageable);

    List<LecturaAguaEntity> findByTenantIdAndPeriodoAnioAndPeriodoMes(String tenantId, Integer periodoAnio, Integer periodoMes);

    List<LecturaAguaEntity> findByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(String tenantId, Integer periodoAnio, Integer periodoMes, EstatusLecturaAgua estatus);

    @Query("SELECT l FROM LecturaAguaEntity l JOIN FETCH l.casa WHERE l.tenantId = :tenantId AND l.periodoAnio = :anio AND l.periodoMes = :mes AND l.estatus = :estatus")
    List<LecturaAguaEntity> findByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatusWithCasa(
            @Param("tenantId") String tenantId,
            @Param("anio") Integer anio,
            @Param("mes") Integer mes,
            @Param("estatus") EstatusLecturaAgua estatus);

    long countByTenantIdAndPeriodoAnioAndPeriodoMes(String tenantId, Integer periodoAnio, Integer periodoMes);

    long countByTenantIdAndPeriodoAnioAndPeriodoMesAndEstatus(String tenantId, Integer periodoAnio, Integer periodoMes, EstatusLecturaAgua estatus);

    Optional<LecturaAguaEntity> findByTenantIdAndId(String tenantId, UUID id);

    @Query("SELECT COALESCE(SUM(l.consumoM3), 0) FROM LecturaAguaEntity l WHERE l.tenantId = :tenantId AND l.periodoAnio = :anio AND l.periodoMes = :mes")
    BigDecimal sumConsumoM3PorPeriodo(@Param("tenantId") String tenantId, @Param("anio") Integer anio, @Param("mes") Integer mes);

    @Query("SELECT COALESCE(SUM(l.consumoM3), 0) FROM LecturaAguaEntity l WHERE l.tenantId = :tenantId AND l.periodoAnio = :anio AND l.periodoMes = :mes AND l.casa.esAreaComun = true")
    BigDecimal sumConsumoAreasComunesPorPeriodo(@Param("tenantId") String tenantId, @Param("anio") Integer anio, @Param("mes") Integer mes);

    @Query("SELECT l FROM LecturaAguaEntity l WHERE l.tenantId = :tenantId AND (l.periodoAnio < :anio OR (l.periodoAnio = :anio AND l.periodoMes < :mes)) ORDER BY l.periodoAnio DESC, l.periodoMes DESC")
    List<LecturaAguaEntity> findLecturasAnterioresAlPeriodo(@Param("tenantId") String tenantId, @Param("anio") Integer anio, @Param("mes") Integer mes);

    @Query("SELECT l FROM LecturaAguaEntity l WHERE l.tenantId = :tenantId AND l.casa.id = :casaId AND (l.periodoAnio < :anio OR (l.periodoAnio = :anio AND l.periodoMes < :mes)) ORDER BY l.periodoAnio DESC, l.periodoMes DESC")
    List<LecturaAguaEntity> findLecturasAnterioresDeCasa(@Param("tenantId") String tenantId, @Param("casaId") UUID casaId, @Param("anio") Integer anio, @Param("mes") Integer mes, Pageable pageable);

    @Query("SELECT COALESCE(SUM(l.montoTotal), 0) FROM LecturaAguaEntity l WHERE l.tenantId = :tenantId AND l.periodoAnio = :anio AND l.periodoMes = :mes")
    BigDecimal sumMontoTotalPorPeriodo(@Param("tenantId") String tenantId, @Param("anio") Integer anio, @Param("mes") Integer mes);

    @Query("SELECT COALESCE(SUM(l.cuotaFija), 0) FROM LecturaAguaEntity l WHERE l.tenantId = :tenantId AND l.periodoAnio = :anio AND l.periodoMes = :mes")
    BigDecimal sumCuotaFijaPorPeriodo(@Param("tenantId") String tenantId, @Param("anio") Integer anio, @Param("mes") Integer mes);

    List<LecturaAguaEntity> findByTenantIdAndCasaIdOrderByPeriodoAnioDescPeriodoMesDesc(String tenantId, UUID casaId, Pageable pageable);

    List<LecturaAguaEntity> findByTenantIdAndCasaIdAndEstatusOrderByPeriodoAnioDescPeriodoMesDesc(
            String tenantId, UUID casaId, EstatusLecturaAgua estatus, Pageable pageable);

    List<LecturaAguaEntity> findByTenantIdAndCasaIdAndEstatusAndPeriodoAnioInOrderByPeriodoAnioAscPeriodoMesAsc(
            String tenantId, UUID casaId, EstatusLecturaAgua estatus, Collection<Integer> anios);

    @Query("SELECT l FROM LecturaAguaEntity l WHERE l.tenantId = :tenantId AND (l.periodoAnio < :anioLimite OR (l.periodoAnio = :anioLimite AND l.periodoMes <= :mesLimite)) AND (l.fotoMedidorUrl IS NOT NULL)")
    List<LecturaAguaEntity> findLecturasAntiguasConFotos(@Param("tenantId") String tenantId, @Param("anioLimite") Integer anioLimite, @Param("mesLimite") Integer mesLimite);

    boolean existsByFotoMedidorUrl(String fotoMedidorUrl);

    @Query("""
        SELECT l FROM LecturaAguaEntity l
        WHERE l.fotoMedidorUrl IS NOT NULL
          AND EXISTS (
              SELECT 1 FROM CargoCasaEntity c
              WHERE c.tenantId = l.tenantId
                AND c.tipoCargo = com.gotremi.modules.condominio.enums.TipoCargo.AGUA
                AND c.idReferencia = l.id
                AND c.estatus = com.gotremi.modules.condominio.enums.EstatusCargo.PAGADO
                AND c.fechaPagoCompleto IS NOT NULL
                AND c.fechaPagoCompleto <= :limiteFecha
          )
    """)
    List<LecturaAguaEntity> findLecturasPagadasConFotoAntiguas(@Param("limiteFecha") OffsetDateTime limiteFecha);

    @Query("""
        SELECT l FROM LecturaAguaEntity l
        WHERE l.fotoMedidorUrl IS NOT NULL
          AND (l.casa.esAreaComun = true OR l.esHistorico = true)
          AND l.estatus = com.gotremi.modules.condominio.enums.EstatusLecturaAgua.APROBADA
          AND l.fechaAprobacion IS NOT NULL
          AND l.fechaAprobacion <= :limiteFecha
    """)
    List<LecturaAguaEntity> findLecturasAreaComunAprobadasConFotoAntiguas(@Param("limiteFecha") OffsetDateTime limiteFecha);

    @Query("""
        SELECT l FROM LecturaAguaEntity l
        WHERE l.fotoMedidorUrl IS NOT NULL
          AND l.createdAt <= :limiteFecha
          AND NOT EXISTS (
              SELECT 1 FROM CargoCasaEntity c
              WHERE c.tenantId = l.tenantId
                AND c.tipoCargo = com.gotremi.modules.condominio.enums.TipoCargo.AGUA
                AND c.idReferencia = l.id
                AND c.estatus = com.gotremi.modules.condominio.enums.EstatusCargo.PAGADO
          )
    """)
    List<LecturaAguaEntity> findLecturasNoPagadasConFotoAntiguas(@Param("limiteFecha") OffsetDateTime limiteFecha);

    @Query("SELECT MAX(l.fechaLectura) FROM LecturaAguaEntity l WHERE l.tenantId = :tenantId AND l.periodoAnio = :anio AND l.periodoMes = :mes")
    LocalDate findMaxFechaLecturaPorPeriodo(@Param("tenantId") String tenantId, @Param("anio") Integer anio, @Param("mes") Integer mes);

    @Query("SELECT MIN(l.fechaLectura) FROM LecturaAguaEntity l WHERE l.tenantId = :tenantId AND l.periodoAnio = :anio AND l.periodoMes = :mes")
    LocalDate findMinFechaLecturaPorPeriodo(@Param("tenantId") String tenantId, @Param("anio") Integer anio, @Param("mes") Integer mes);

    @Query("""
        SELECT l FROM LecturaAguaEntity l
        WHERE l.tenantId = :tenantId
          AND l.casa.id = :casaId
          AND (l.periodoAnio = :anioAnterior
               OR (l.periodoAnio = :anioActual AND l.periodoMes <= :mesActual))
        ORDER BY l.periodoAnio ASC, l.periodoMes ASC
    """)
    List<LecturaAguaEntity> findHistorialComparativoAnualHastaPeriodo(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId,
            @Param("anioAnterior") Integer anioAnterior,
            @Param("anioActual") Integer anioActual,
            @Param("mesActual") Integer mesActual);
}
