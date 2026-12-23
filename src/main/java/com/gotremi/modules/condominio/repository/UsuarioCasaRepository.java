package com.gotremi.modules.condominio.repository;

import com.gotremi.modules.condominio.entity.UsuarioCasaEntity;
import com.gotremi.modules.condominio.enums.EstatusAprobacion;
import com.gotremi.modules.condominio.enums.TipoRelacionUsuario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UsuarioCasaRepository extends JpaRepository<UsuarioCasaEntity, UUID> {

    Optional<UsuarioCasaEntity> findByTenantIdAndId(String tenantId, UUID id);

    Optional<UsuarioCasaEntity> findByTenantIdAndUsuarioIdAndCasaId(String tenantId, UUID usuarioId, UUID casaId);

    boolean existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
            String tenantId,
            UUID usuarioId,
            UUID casaId,
            Collection<EstatusAprobacion> estatuses
    );

    @Query("""
        SELECT uc FROM UsuarioCasaEntity uc
        JOIN FETCH uc.casa c
        WHERE uc.tenantId = :tenantId
          AND uc.casa.id = :casaId
          AND uc.esPropietarioPrincipal = true
          AND uc.estatusAprobacion IN :estatuses
    """)
    Optional<UsuarioCasaEntity> findPropietarioPrincipalActivo(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId,
            @Param("estatuses") Collection<EstatusAprobacion> estatuses
    );

    @Query("""
        SELECT uc FROM UsuarioCasaEntity uc
        JOIN FETCH uc.casa c
        WHERE uc.tenantId = :tenantId
          AND uc.casa.id IN :casaIds
          AND uc.esPropietarioPrincipal = true
          AND uc.estatusAprobacion IN :estatuses
    """)
    List<UsuarioCasaEntity> findPropietariosPrincipalesPorCasas(
            @Param("tenantId") String tenantId,
            @Param("casaIds") Collection<UUID> casaIds,
            @Param("estatuses") Collection<EstatusAprobacion> estatuses
    );

    @Query("""
        SELECT uc FROM UsuarioCasaEntity uc
        JOIN FETCH uc.casa c
        WHERE uc.tenantId = :tenantId
          AND uc.casa.id = :casaId
          AND (:estatus IS NULL OR uc.estatusAprobacion = :estatus)
    """)
    Page<UsuarioCasaEntity> findByTenantIdAndCasaIdAndEstatus(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId,
            @Param("estatus") EstatusAprobacion estatus,
            Pageable pageable
    );

    @Query("""
        SELECT uc FROM UsuarioCasaEntity uc
        JOIN FETCH uc.casa c
        WHERE uc.tenantId = :tenantId
          AND uc.casa.id = :casaId
          AND uc.estatusAprobacion IN :estatuses
    """)
    Page<UsuarioCasaEntity> findByTenantIdAndCasaIdAndEstatusIn(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId,
            @Param("estatuses") Collection<EstatusAprobacion> estatuses,
            Pageable pageable
    );

    @Query("""
        SELECT uc FROM UsuarioCasaEntity uc
        JOIN FETCH uc.casa c
        WHERE uc.tenantId = :tenantId
          AND uc.casa.id = :casaId
    """)
    Page<UsuarioCasaEntity> findByTenantIdAndCasaId(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId,
            Pageable pageable
    );

    @Query("""
        SELECT uc FROM UsuarioCasaEntity uc
        JOIN FETCH uc.casa c
        WHERE uc.tenantId = :tenantId
          AND uc.usuarioId = :usuarioId
        ORDER BY uc.esFavorita DESC, uc.createdAt DESC
    """)
    Page<UsuarioCasaEntity> findByTenantIdAndUsuarioId(
            @Param("tenantId") String tenantId,
            @Param("usuarioId") UUID usuarioId,
            Pageable pageable
    );

    @Query("""
        SELECT uc FROM UsuarioCasaEntity uc
        JOIN FETCH uc.casa c
        WHERE uc.tenantId = :tenantId
          AND uc.usuarioId = :usuarioId
          AND uc.estatusAprobacion IN :estatuses
        ORDER BY uc.esFavorita DESC, uc.createdAt DESC
    """)
    Page<UsuarioCasaEntity> findByTenantIdAndUsuarioIdAndEstatusIn(
            @Param("tenantId") String tenantId,
            @Param("usuarioId") UUID usuarioId,
            @Param("estatuses") Collection<EstatusAprobacion> estatuses,
            Pageable pageable
    );

    @org.springframework.data.jpa.repository.Modifying
    @Query("""
        UPDATE UsuarioCasaEntity uc
        SET uc.esFavorita = false
        WHERE uc.tenantId = :tenantId
          AND uc.usuarioId = :usuarioId
          AND uc.esFavorita = true
    """)
    void desmarcarTodasFavoritasDelUsuario(
            @Param("tenantId") String tenantId,
            @Param("usuarioId") UUID usuarioId
    );

    boolean existsByTenantIdAndUsuarioIdAndEsFavoritaTrue(String tenantId, UUID usuarioId);

    @Query("""
        SELECT uc FROM UsuarioCasaEntity uc
        JOIN FETCH uc.casa c
        WHERE uc.tenantId = :tenantId
          AND uc.estatusAprobacion = :estatusAprobacion
    """)
    Page<UsuarioCasaEntity> findByTenantIdAndEstatusAprobacion(
            @Param("tenantId") String tenantId,
            @Param("estatusAprobacion") EstatusAprobacion estatusAprobacion,
            Pageable pageable
    );

    @Query("""
        SELECT uc FROM UsuarioCasaEntity uc
        JOIN FETCH uc.casa c
        WHERE uc.tenantId = :tenantId
          AND uc.casa.id = :casaId
          AND uc.estatusAprobacion IN :estatuses
    """)
    List<UsuarioCasaEntity> findResidentesActivosPorCasa(
            @Param("tenantId") String tenantId,
            @Param("casaId") UUID casaId,
            @Param("estatuses") Collection<EstatusAprobacion> estatuses
    );

    @Query(
        value = """
            SELECT uc FROM UsuarioCasaEntity uc
            JOIN FETCH uc.casa c
            WHERE uc.tenantId = :tenantId
              AND (:estatus IS NULL OR uc.estatusAprobacion = :estatus)
              AND (:casaId IS NULL OR c.id = :casaId)
              AND (:tipoRelacion IS NULL OR uc.tipoRelacion = :tipoRelacion)
              AND (CAST(:vivienda AS String) IS NULL
                   OR LOWER(c.numeroIdentificador) LIKE LOWER(CONCAT('%', CAST(:vivienda AS String), '%'))
                   OR (c.calleManzana IS NOT NULL AND LOWER(c.calleManzana) LIKE LOWER(CONCAT('%', CAST(:vivienda AS String), '%'))))
              AND (CAST(:desde AS java.time.OffsetDateTime) IS NULL OR uc.createdAt >= :desde)
              AND (CAST(:hasta AS java.time.OffsetDateTime) IS NULL OR uc.createdAt <= :hasta)
        """,
        countQuery = """
            SELECT COUNT(uc) FROM UsuarioCasaEntity uc
            JOIN uc.casa c
            WHERE uc.tenantId = :tenantId
              AND (:estatus IS NULL OR uc.estatusAprobacion = :estatus)
              AND (:casaId IS NULL OR c.id = :casaId)
              AND (:tipoRelacion IS NULL OR uc.tipoRelacion = :tipoRelacion)
              AND (CAST(:vivienda AS String) IS NULL
                   OR LOWER(c.numeroIdentificador) LIKE LOWER(CONCAT('%', CAST(:vivienda AS String), '%'))
                   OR (c.calleManzana IS NOT NULL AND LOWER(c.calleManzana) LIKE LOWER(CONCAT('%', CAST(:vivienda AS String), '%'))))
              AND (CAST(:desde AS java.time.OffsetDateTime) IS NULL OR uc.createdAt >= :desde)
              AND (CAST(:hasta AS java.time.OffsetDateTime) IS NULL OR uc.createdAt <= :hasta)
        """
    )
    Page<UsuarioCasaEntity> findSolicitudesConFiltros(
            @Param("tenantId") String tenantId,
            @Param("estatus") EstatusAprobacion estatus,
            @Param("casaId") UUID casaId,
            @Param("vivienda") String vivienda,
            @Param("tipoRelacion") TipoRelacionUsuario tipoRelacion,
            @Param("desde") OffsetDateTime desde,
            @Param("hasta") OffsetDateTime hasta,
            Pageable pageable
    );

    @Query("""
        SELECT uc.casa.id FROM UsuarioCasaEntity uc
        WHERE uc.tenantId = :tenantId
          AND uc.usuarioId = :usuarioId
          AND uc.esPropietarioPrincipal = true
          AND uc.estatusAprobacion IN :estatuses
    """)
    List<UUID> findCasaIdsPropietarioPrincipalActivo(
            @Param("tenantId") String tenantId,
            @Param("usuarioId") UUID usuarioId,
            @Param("estatuses") Collection<EstatusAprobacion> estatuses
    );

    @Query("""
        SELECT DISTINCT uc.casa.id FROM UsuarioCasaEntity uc
        WHERE uc.tenantId = :tenantId
          AND uc.usuarioId = :usuarioId
          AND uc.estatusAprobacion IN :estatuses
    """)
    List<UUID> findCasaIdsAprobadasByTenantIdAndUsuarioId(
            @Param("tenantId") String tenantId,
            @Param("usuarioId") UUID usuarioId,
            @Param("estatuses") Collection<EstatusAprobacion> estatuses
    );

    @Query("""
        SELECT COUNT(uc.id) FROM UsuarioCasaEntity uc
        WHERE uc.tenantId = :tenantId
          AND uc.usuarioId = :usuarioId
          AND uc.tipoRelacion = :tipoRelacion
          AND uc.estatusAprobacion IN :estatuses
    """)
    long countCasasActivasComoPropietario(
            @Param("tenantId") String tenantId,
            @Param("usuarioId") UUID usuarioId,
            @Param("tipoRelacion") TipoRelacionUsuario tipoRelacion,
            @Param("estatuses") Collection<EstatusAprobacion> estatuses
    );

    @Query(
        value = """
            SELECT uc FROM UsuarioCasaEntity uc
            JOIN FETCH uc.casa c
            WHERE uc.tenantId = :tenantId
              AND c.id IN :casaIds
              AND (:estatus IS NULL OR uc.estatusAprobacion = :estatus)
              AND (:casaId IS NULL OR c.id = :casaId)
              AND (:tipoRelacion IS NULL OR uc.tipoRelacion = :tipoRelacion)
              AND (CAST(:vivienda AS String) IS NULL
                   OR LOWER(c.numeroIdentificador) LIKE LOWER(CONCAT('%', CAST(:vivienda AS String), '%'))
                   OR (c.calleManzana IS NOT NULL AND LOWER(c.calleManzana) LIKE LOWER(CONCAT('%', CAST(:vivienda AS String), '%'))))
              AND (CAST(:desde AS java.time.OffsetDateTime) IS NULL OR uc.createdAt >= :desde)
              AND (CAST(:hasta AS java.time.OffsetDateTime) IS NULL OR uc.createdAt <= :hasta)
        """,
        countQuery = """
            SELECT COUNT(uc) FROM UsuarioCasaEntity uc
            JOIN uc.casa c
            WHERE uc.tenantId = :tenantId
              AND c.id IN :casaIds
              AND (:estatus IS NULL OR uc.estatusAprobacion = :estatus)
              AND (:casaId IS NULL OR c.id = :casaId)
              AND (:tipoRelacion IS NULL OR uc.tipoRelacion = :tipoRelacion)
              AND (CAST(:vivienda AS String) IS NULL
                   OR LOWER(c.numeroIdentificador) LIKE LOWER(CONCAT('%', CAST(:vivienda AS String), '%'))
                   OR (c.calleManzana IS NOT NULL AND LOWER(c.calleManzana) LIKE LOWER(CONCAT('%', CAST(:vivienda AS String), '%'))))
              AND (CAST(:desde AS java.time.OffsetDateTime) IS NULL OR uc.createdAt >= :desde)
              AND (CAST(:hasta AS java.time.OffsetDateTime) IS NULL OR uc.createdAt <= :hasta)
        """
    )
    Page<UsuarioCasaEntity> findSolicitudesConFiltrosPorCasas(
            @Param("tenantId") String tenantId,
            @Param("casaIds") Collection<UUID> casaIds,
            @Param("estatus") EstatusAprobacion estatus,
            @Param("casaId") UUID casaId,
            @Param("vivienda") String vivienda,
            @Param("tipoRelacion") TipoRelacionUsuario tipoRelacion,
            @Param("desde") OffsetDateTime desde,
            @Param("hasta") OffsetDateTime hasta,
            Pageable pageable
    );
}
