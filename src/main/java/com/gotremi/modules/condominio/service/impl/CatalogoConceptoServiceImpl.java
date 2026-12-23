package com.gotremi.modules.condominio.service.impl;

import com.gotremi.modules.condominio.dto.CatalogoConceptoRequestDTO;
import com.gotremi.modules.condominio.dto.CatalogoConceptoResponseDTO;
import com.gotremi.modules.condominio.dto.ConceptoDisponibleResidenteDTO;
import com.gotremi.modules.condominio.entity.CatalogoConceptoEntity;
import com.gotremi.modules.condominio.enums.FrecuenciaConcepto;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.CatalogoConceptoRepository;
import com.gotremi.modules.condominio.service.CatalogoConceptoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CatalogoConceptoServiceImpl implements CatalogoConceptoService {

    private final CatalogoConceptoRepository conceptoRepository;

    @Override
    @Transactional
    public CatalogoConceptoResponseDTO crearConcepto(CatalogoConceptoRequestDTO requestDTO, String tenantId, UUID usuarioEjecutor) {
        log.debug("Paso 1/4 - Validando datos para creación de concepto. tenantId={}, clave={}",
                tenantId, requestDTO.clave());

        String claveNormalizada = requestDTO.clave().trim().toUpperCase();

        if (conceptoRepository.existsByTenantIdAndClave(tenantId, claveNormalizada)) {
            log.warn("Conflicto: Ya existe un concepto con la clave {} en el tenant {}", claveNormalizada, tenantId);
            throw new CondominioException(CondominioErrorCode.ERR_CONCEPTO_CLAVE_DUPLICADA);
        }

        if (requestDTO.montoBase() != null && requestDTO.montoBase().compareTo(BigDecimal.ZERO) < 0) {
            throw new CondominioException(CondominioErrorCode.ERR_CONCEPTO_MONTO_INVALIDO);
        }

        log.debug("Paso 2/4 - Construyendo entidad CatalogoConceptoEntity.");
        CatalogoConceptoEntity entity = CatalogoConceptoEntity.builder()
                .tenantId(tenantId)
                .clave(claveNormalizada)
                .nombre(requestDTO.nombre().trim())
                .descripcion(requestDTO.descripcion() != null ? requestDTO.descripcion().trim() : null)
                .tipoCargo(requestDTO.tipoCargo())
                .montoBase(requestDTO.montoBase() != null ? requestDTO.montoBase() : BigDecimal.ZERO)
                .esMontoEditable(requestDTO.esMontoEditable() != null ? requestDTO.esMontoEditable() : false)
                .esRecurrente(requestDTO.esRecurrente() != null ? requestDTO.esRecurrente() : false)
                .frecuencia(requestDTO.frecuencia() != null ? requestDTO.frecuencia() : FrecuenciaConcepto.EVENTUAL)
                .diaCorteSugerido(requestDTO.diaCorteSugerido())
                .diasParaVencimiento(requestDTO.diasParaVencimiento() != null ? requestDTO.diasParaVencimiento() : 10)
                .permiteSolicitudResidente(requestDTO.permiteSolicitudResidente() != null ? requestDTO.permiteSolicitudResidente() : false)
                .requiereInventario(requestDTO.requiereInventario() != null
                        ? requestDTO.requiereInventario()
                        : requestDTO.tipoCargo() == TipoCargo.SOLICITUD_TAG)
                .iconoUrl(requestDTO.iconoUrl())
                .activo(requestDTO.activo() != null ? requestDTO.activo() : true)
                .createdBy(usuarioEjecutor)
                .updatedBy(usuarioEjecutor)
                .build();

        log.debug("Paso 3/4 - Persistiendo nuevo concepto en catálogo.");
        CatalogoConceptoEntity saved = conceptoRepository.save(entity);

        log.info("Paso 4/4 - Concepto creado exitosamente. id={}, clave={}", saved.getId(), saved.getClave());
        return CatalogoConceptoResponseDTO.fromEntity(saved);
    }

    @Override
    @Transactional
    public CatalogoConceptoResponseDTO actualizarConcepto(UUID id, CatalogoConceptoRequestDTO requestDTO, String tenantId, UUID usuarioEjecutor) {
        log.debug("Paso 1/4 - Buscando y validando concepto a actualizar. id={}, tenantId={}", id, tenantId);

        CatalogoConceptoEntity entity = conceptoRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CONCEPTO_NOT_FOUND));

        String claveNormalizada = requestDTO.clave().trim().toUpperCase();
        if (conceptoRepository.existsByTenantIdAndClaveAndIdNot(tenantId, claveNormalizada, id)) {
            log.warn("Conflicto: La clave {} ya está en uso por otro concepto en el tenant {}", claveNormalizada, tenantId);
            throw new CondominioException(CondominioErrorCode.ERR_CONCEPTO_CLAVE_DUPLICADA);
        }

        if (requestDTO.montoBase() != null && requestDTO.montoBase().compareTo(BigDecimal.ZERO) < 0) {
            throw new CondominioException(CondominioErrorCode.ERR_CONCEPTO_MONTO_INVALIDO);
        }

        log.debug("Paso 2/4 - Actualizando atributos del concepto.");
        entity.setClave(claveNormalizada);
        entity.setNombre(requestDTO.nombre().trim());
        entity.setDescripcion(requestDTO.descripcion() != null ? requestDTO.descripcion().trim() : null);
        entity.setTipoCargo(requestDTO.tipoCargo());
        entity.setMontoBase(requestDTO.montoBase() != null ? requestDTO.montoBase() : BigDecimal.ZERO);
        entity.setEsMontoEditable(requestDTO.esMontoEditable() != null ? requestDTO.esMontoEditable() : false);
        entity.setEsRecurrente(requestDTO.esRecurrente() != null ? requestDTO.esRecurrente() : false);
        entity.setFrecuencia(requestDTO.frecuencia() != null ? requestDTO.frecuencia() : FrecuenciaConcepto.EVENTUAL);
        entity.setDiaCorteSugerido(requestDTO.diaCorteSugerido());
        entity.setDiasParaVencimiento(requestDTO.diasParaVencimiento() != null ? requestDTO.diasParaVencimiento() : 10);
        entity.setPermiteSolicitudResidente(requestDTO.permiteSolicitudResidente() != null ? requestDTO.permiteSolicitudResidente() : false);
        if (requestDTO.requiereInventario() != null) {
            entity.setRequiereInventario(requestDTO.requiereInventario());
        }
        entity.setIconoUrl(requestDTO.iconoUrl());
        if (requestDTO.activo() != null) {
            entity.setActivo(requestDTO.activo());
        }
        entity.setUpdatedBy(usuarioEjecutor);

        log.debug("Paso 3/4 - Persistiendo cambios en concepto.");
        CatalogoConceptoEntity saved = conceptoRepository.save(entity);

        log.info("Paso 4/4 - Concepto actualizado exitosamente. id={}, clave={}", saved.getId(), saved.getClave());
        return CatalogoConceptoResponseDTO.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public CatalogoConceptoResponseDTO obtenerConceptoPorId(UUID id, String tenantId) {
        log.debug("Consultando concepto por ID. id={}, tenantId={}", id, tenantId);
        CatalogoConceptoEntity entity = conceptoRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CONCEPTO_NOT_FOUND));
        return CatalogoConceptoResponseDTO.fromEntity(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public CatalogoConceptoResponseDTO obtenerConceptoPorClave(String clave, String tenantId) {
        log.debug("Consultando concepto por clave. clave={}, tenantId={}", clave, tenantId);
        CatalogoConceptoEntity entity = conceptoRepository.findByTenantIdAndClave(tenantId, clave.trim().toUpperCase())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CONCEPTO_NOT_FOUND));
        return CatalogoConceptoResponseDTO.fromEntity(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CatalogoConceptoResponseDTO> listarConceptos(String tenantId, Boolean activo, TipoCargo tipoCargo,
                                                             FrecuenciaConcepto frecuencia, Boolean permiteSolicitudResidente,
                                                             String search, Pageable pageable) {
        log.debug("Listando conceptos con filtros. tenantId={}, activo={}, tipoCargo={}, search={}",
                tenantId, activo, tipoCargo, search);
        return conceptoRepository.findWithFilters(tenantId, activo, tipoCargo, frecuencia, permiteSolicitudResidente, search, pageable)
                .map(CatalogoConceptoResponseDTO::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ConceptoDisponibleResidenteDTO> listarConceptosDisponiblesResidente(
            String tenantId, TipoCargo tipoCargo, String search, Pageable pageable) {
        log.debug("Paso 1/2 - Consultando conceptos disponibles para residentes con filtros y paginación. tenantId={}, tipoCargo={}, search={}",
                tenantId, tipoCargo, search);

        Page<CatalogoConceptoEntity> pageEntities = conceptoRepository.findDisponiblesResidente(
                tenantId, tipoCargo, search, pageable);

        log.info("Paso 2/2 - Conceptos disponibles obtenidos exitosamente. total={}, paginas={}, paginaActual={}",
                pageEntities.getTotalElements(), pageEntities.getTotalPages(), pageEntities.getNumber());

        return pageEntities.map(ConceptoDisponibleResidenteDTO::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConceptoDisponibleResidenteDTO> listarConceptosDisponiblesResidente(String tenantId) {
        log.debug("Paso 1/2 - Consultando catálogo completo de conceptos para residentes (sin paginar). tenantId={}", tenantId);
        List<CatalogoConceptoEntity> entities = conceptoRepository
                .findByTenantIdAndPermiteSolicitudResidenteTrueAndActivoTrueOrderByNombreAsc(tenantId);
        log.info("Paso 2/2 - Conceptos para residentes obtenidos (sin paginar). total={}", entities.size());
        return entities.stream().map(ConceptoDisponibleResidenteDTO::fromEntity).toList();
    }

    @Override
    @Transactional
    public CatalogoConceptoResponseDTO cambiarEstatusActivo(UUID id, boolean activo, String tenantId, UUID usuarioEjecutor) {
        log.debug("Cambiando estatus activo de concepto. id={}, activo={}, tenantId={}", id, activo, tenantId);
        CatalogoConceptoEntity entity = conceptoRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CONCEPTO_NOT_FOUND));

        entity.setActivo(activo);
        entity.setUpdatedBy(usuarioEjecutor);
        CatalogoConceptoEntity saved = conceptoRepository.save(entity);

        log.info("Estatus de concepto modificado. id={}, nuevoActivo={}", saved.getId(), saved.getActivo());
        return CatalogoConceptoResponseDTO.fromEntity(saved);
    }

    @Override
    @Transactional
    public void eliminarConcepto(UUID id, String tenantId, UUID usuarioEjecutor) {
        log.debug("Eliminando concepto por ID. id={}, tenantId={}", id, tenantId);
        CatalogoConceptoEntity entity = conceptoRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CONCEPTO_NOT_FOUND));

        conceptoRepository.delete(entity);
        log.info("Concepto eliminado exitosamente del catálogo. id={}", id);
    }
}
