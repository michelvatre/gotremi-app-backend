package com.gotremi.modules.condominio.service.impl;

import com.gotremi.modules.condominio.dto.CasaFilterRequest;
import com.gotremi.modules.condominio.dto.CasaRequestDTO;
import com.gotremi.modules.condominio.dto.CasaResponseDTO;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.service.CasaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CasaServiceImpl implements CasaService {

    private final CasaRepository casaRepository;
    private final CargoCasaRepository cargoCasaRepository;

    private static final List<EstatusCargo> ESTATUS_CARGOS_PENDIENTES = List.of(
            EstatusCargo.PENDIENTE,
            EstatusCargo.PAGADO_PARCIAL,
            EstatusCargo.VENCIDO
    );

    @Override
    @Transactional
    public CasaResponseDTO crearCasa(CasaRequestDTO requestDTO, String tenantId, UUID usuarioEjecutor) {
        log.debug("Paso 1/4 - Validando unicidad y datos para nueva casa. tenantId={}, numero={}",
                tenantId, requestDTO.numeroIdentificador());

        if (tenantId == null || tenantId.isBlank()) {
            throw new CondominioException(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED);
        }

        String numeroIdentificador = requestDTO.numeroIdentificador().trim();
        if (casaRepository.existsByTenantIdAndNumeroIdentificadorIgnoreCase(tenantId, numeroIdentificador)) {
            log.warn("Fallo de negocio: La casa con identificador '{}' ya existe en el tenant '{}'",
                    numeroIdentificador, tenantId);
            throw new CondominioException(CondominioErrorCode.ERR_CASA_DUPLICADA);
        }

        log.debug("Paso 2/4 - Mapeando y construyendo CasaEntity.");
        CasaEntity entity = CasaEntity.builder()
                .tenantId(tenantId)
                .numeroIdentificador(numeroIdentificador)
                .calleManzana(requestDTO.calleManzana() != null ? requestDTO.calleManzana().trim() : null)
                .tipoUnidad(requestDTO.tipoUnidad())
                .metrosCuadrados(requestDTO.metrosCuadrados() != null ? requestDTO.metrosCuadrados() : BigDecimal.ZERO)
                .numeroMedidorAgua(requestDTO.numeroMedidorAgua() != null ? requestDTO.numeroMedidorAgua().trim() : null)
                .saldoAFavor(BigDecimal.ZERO)
                .totalAdeudo(BigDecimal.ZERO)
                .estatus(requestDTO.estatus() != null ? requestDTO.estatus() : EstatusCasa.ACTIVA)
                .esAreaComun(Boolean.TRUE.equals(requestDTO.esAreaComun()))
                .createdBy(usuarioEjecutor)
                .updatedBy(usuarioEjecutor)
                .build();

        log.debug("Paso 3/4 - Persistiendo casa en esquema condominio.");
        CasaEntity saved = casaRepository.save(entity);

        log.info("Paso 4/4 - Casa registrada exitosamente. id={}, tenantId={}, numero={}",
                saved.getId(), tenantId, saved.getNumeroIdentificador());
        return CasaResponseDTO.fromEntity(saved);
    }

    @Override
    @Transactional
    public CasaResponseDTO actualizarCasa(UUID id, CasaRequestDTO requestDTO, String tenantId, UUID usuarioEjecutor) {
        log.debug("Paso 1/4 - Localizando casa para actualización. id={}, tenantId={}", id, tenantId);

        CasaEntity entity = casaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        String nuevoNumero = requestDTO.numeroIdentificador().trim();
        if (casaRepository.existsByTenantIdAndNumeroIdentificadorIgnoreCaseAndIdNot(tenantId, nuevoNumero, id)) {
            log.warn("Fallo de negocio: Ya existe otra casa con el número '{}' en el tenant '{}'", nuevoNumero, tenantId);
            throw new CondominioException(CondominioErrorCode.ERR_CASA_DUPLICADA);
        }

        log.debug("Paso 2/4 - Aplicando modificaciones en CasaEntity.");
        entity.setNumeroIdentificador(nuevoNumero);
        entity.setCalleManzana(requestDTO.calleManzana() != null ? requestDTO.calleManzana().trim() : null);
        entity.setTipoUnidad(requestDTO.tipoUnidad());
        entity.setMetrosCuadrados(requestDTO.metrosCuadrados() != null ? requestDTO.metrosCuadrados() : BigDecimal.ZERO);
        entity.setNumeroMedidorAgua(requestDTO.numeroMedidorAgua() != null ? requestDTO.numeroMedidorAgua().trim() : null);
        if (requestDTO.estatus() != null) {
            entity.setEstatus(requestDTO.estatus());
        }
        if (requestDTO.esAreaComun() != null) {
            entity.setEsAreaComun(requestDTO.esAreaComun());
        }
        entity.setUpdatedBy(usuarioEjecutor);

        log.debug("Paso 3/4 - Guardando cambios en base de datos.");
        CasaEntity updated = casaRepository.save(entity);
        BigDecimal adeudoReal = cargoCasaRepository.sumMontoPendientePorCasa(tenantId, updated.getId(), ESTATUS_CARGOS_PENDIENTES);

        log.info("Paso 4/4 - Casa actualizada exitosamente. id={}, numero={}", updated.getId(), updated.getNumeroIdentificador());
        return CasaResponseDTO.fromEntity(updated, adeudoReal);
    }

    @Override
    @Transactional(readOnly = true)
    public CasaResponseDTO obtenerCasaPorId(UUID id, String tenantId) {
        log.debug("Paso 1/2 - Buscando casa por ID. id={}, tenantId={}", id, tenantId);
        CasaEntity entity = casaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        BigDecimal adeudoReal = cargoCasaRepository.sumMontoPendientePorCasa(tenantId, entity.getId(), ESTATUS_CARGOS_PENDIENTES);
        log.info("Paso 2/2 - Casa localizada correctamente. id={}, numero={}", entity.getId(), entity.getNumeroIdentificador());
        return CasaResponseDTO.fromEntity(entity, adeudoReal);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CasaResponseDTO> listarCasasPaginado(String tenantId, CasaFilterRequest filter, Pageable pageable) {
        EstatusCasa estatus = filter != null ? filter.getEstatus() : null;
        String filtroTexto = filter != null ? filter.obtenerFiltroTextoEfectivo() : null;
        return listarCasasPaginado(tenantId, estatus, filtroTexto, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CasaResponseDTO> listarCasasPaginado(String tenantId, EstatusCasa estatus, String filtroTexto, Pageable pageable) {
        log.debug("Paso 1/2 - Consultando lista de casas con paginación. tenantId={}, estatus={}, filtroTexto={}, page={}, size={}",
                tenantId, estatus, filtroTexto, pageable.getPageNumber(), pageable.getPageSize());

        Page<CasaEntity> pageResult = casaRepository.findWithFilters(tenantId, estatus, filtroTexto, pageable);
        return mapearPaginaConAdeudos(tenantId, pageResult);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CasaResponseDTO> listarCasasResidencialesDisponibles(String tenantId, String filtroTexto, Pageable pageable) {
        log.debug("Paso 1/2 - Consultando unidades residenciales activas disponibles (excluyendo áreas comunes). tenantId={}, filtroTexto={}",
                tenantId, filtroTexto);
        Page<CasaEntity> pageResult = casaRepository.findResidencialesDisponibles(tenantId, filtroTexto, pageable);
        return mapearPaginaConAdeudos(tenantId, pageResult);
    }

    private Page<CasaResponseDTO> mapearPaginaConAdeudos(String tenantId, Page<CasaEntity> pageResult) {
        if (pageResult == null || pageResult.isEmpty()) {
            return pageResult != null ? pageResult.map(CasaResponseDTO::fromEntity) : Page.empty();
        }

        Set<UUID> casaIds = pageResult.getContent().stream()
                .map(CasaEntity::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, BigDecimal> adeudosPorCasaMap = obtenerMapaAdeudosRealesPorCasas(tenantId, casaIds);

        return pageResult.map(entity -> CasaResponseDTO.fromEntity(
                entity,
                entity.getId() != null ? adeudosPorCasaMap.get(entity.getId()) : null
        ));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CasaResponseDTO> listarCasasActivasCatalogo(String tenantId) {
        log.debug("Paso 1/2 - Consultando catálogo de casas activas. tenantId={}", tenantId);
        List<CasaEntity> entities = casaRepository.findByTenantIdAndEstatusOrderByNumeroIdentificadorAsc(tenantId, EstatusCasa.ACTIVA);
        Set<UUID> casaIds = entities.stream()
                .map(CasaEntity::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, BigDecimal> adeudosPorCasaMap = obtenerMapaAdeudosRealesPorCasas(tenantId, casaIds);
        log.info("Paso 2/2 - Catálogo de casas activas obtenido. Total={}", entities.size());
        return entities.stream()
                .map(entity -> CasaResponseDTO.fromEntity(
                        entity,
                        entity.getId() != null ? adeudosPorCasaMap.get(entity.getId()) : null
                ))
                .toList();
    }

    private Map<UUID, BigDecimal> obtenerMapaAdeudosRealesPorCasas(String tenantId, Set<UUID> casaIds) {
        if (tenantId == null || tenantId.isBlank() || casaIds == null || casaIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Object[]> filas = cargoCasaRepository.calcularTotalAdeudoPorCasas(
                tenantId,
                casaIds,
                ESTATUS_CARGOS_PENDIENTES
        );
        if (filas == null || filas.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<UUID, BigDecimal> resultado = new HashMap<>();
        for (Object[] fila : filas) {
            if (fila != null && fila.length >= 2 && fila[0] instanceof UUID cId && fila[1] instanceof BigDecimal monto) {
                resultado.put(cId, monto);
            }
        }
        return resultado;
    }

    @Override
    @Transactional
    public void cambiarEstatusCasa(UUID id, EstatusCasa nuevoEstatus, String tenantId, UUID usuarioEjecutor) {
        log.debug("Paso 1/3 - Cambiando estatus de casa. id={}, nuevoEstatus={}, tenantId={}", id, nuevoEstatus, tenantId);

        CasaEntity entity = casaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        entity.setEstatus(nuevoEstatus);
        entity.setUpdatedBy(usuarioEjecutor);
        casaRepository.save(entity);

        log.info("Paso 3/3 - Estatus de casa modificado exitosamente a '{}'. id={}", nuevoEstatus, id);
    }
}
