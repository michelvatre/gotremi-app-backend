package com.gotremi.modules.condominio.service.impl;

import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.entity.AccesoDispositivoEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.SolicitudDispositivoEntity;
import com.gotremi.modules.condominio.enums.EstatusDispositivo;
import com.gotremi.modules.condominio.enums.EstatusSolicitudDispositivo;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.AccesoDispositivoRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.SolicitudDispositivoRepository;
import com.gotremi.modules.condominio.service.AccesoDispositivoService;
import com.gotremi.modules.condominio.service.CargoCasaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gotremi.modules.condominio.entity.CatalogoConceptoEntity;
import com.gotremi.modules.condominio.repository.CatalogoConceptoRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccesoDispositivoServiceImpl implements AccesoDispositivoService {

    private final AccesoDispositivoRepository accesoRepository;
    private final SolicitudDispositivoRepository solicitudRepository;
    private final CasaRepository casaRepository;
    private final CargoCasaService cargoCasaService;
    private final CatalogoConceptoRepository catalogoConceptoRepository;

    @Override
    @Transactional
    public AccesoDispositivoDTO asignarDispositivo(AccesoDispositivoDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/3 - Asignando dispositivo de acceso a casa. tenantId={}, casaId={}, serie={}",
                tenantId, dto.getCasaId(), dto.getNumeroSerieCodigo());

        CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, dto.getCasaId())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        if (accesoRepository.findByTenantIdAndNumeroSerieCodigo(tenantId, dto.getNumeroSerieCodigo().trim()).isPresent()) {
            throw new CondominioException(CondominioErrorCode.ERR_DISP_DUPLICADO);
        }

        AccesoDispositivoEntity entity = AccesoDispositivoEntity.builder()
                .tenantId(tenantId)
                .casa(casa)
                .tipoDispositivo(dto.getTipoDispositivo())
                .numeroSerieCodigo(dto.getNumeroSerieCodigo().trim())
                .descripcionAsignacion(dto.getDescripcionAsignacion())
                .estatus(dto.getEstatus() != null ? dto.getEstatus() : EstatusDispositivo.ACTIVO)
                .fechaEmision(dto.getFechaEmision() != null ? dto.getFechaEmision() : LocalDate.now())
                .createdBy(usuarioId)
                .build();

        AccesoDispositivoEntity saved = accesoRepository.save(entity);
        log.info("Paso 3/3 - Dispositivo asignado exitosamente. id={}, serie={}", saved.getId(), saved.getNumeroSerieCodigo());

        return toAccesoDTO(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public AccesoDispositivoDTO obtenerDispositivoPorId(UUID id, String tenantId) {
        log.debug("Consultando dispositivo por ID. id={}, tenantId={}", id, tenantId);
        AccesoDispositivoEntity entity = accesoRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_DISP_NOT_FOUND));
        return toAccesoDTO(entity);
    }

    @Override
    @Transactional
    public void eliminarDispositivo(UUID id, String tenantId, UUID usuarioId) {
        log.debug("Eliminando dispositivo de acceso. id={}, tenantId={}, usuarioId={}", id, tenantId, usuarioId);
        AccesoDispositivoEntity entity = accesoRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_DISP_NOT_FOUND));

        accesoRepository.delete(entity);
        log.info("Dispositivo de acceso eliminado exitosamente. id={}", id);
    }

    @Override
    @Transactional
    public AccesoDispositivoDTO actualizarEstatusDispositivo(UUID id, EstatusDispositivo estatus, String tenantId, UUID usuarioId) {
        log.debug("Actualizando estatus de dispositivo. id={}, estatus={}, tenantId={}", id, estatus, tenantId);

        AccesoDispositivoEntity entity = accesoRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_DISP_NOT_FOUND));

        entity.setEstatus(estatus);
        entity.setUpdatedBy(usuarioId);
        AccesoDispositivoEntity saved = accesoRepository.save(entity);

        return toAccesoDTO(saved);
    }

    @Override
    @Transactional
    public SolicitudDispositivoResponseDTO solicitarDispositivo(SolicitudDispositivoRequestDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/3 - Solicitando dispositivo de acceso. casaId={}, tipo={}, cantidad={}",
                dto.getCasaId(), dto.getTipoDispositivo(), dto.getCantidad());

        CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, dto.getCasaId())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        BigDecimal costoUnitario = dto.getCostoUnitario();
        Optional<CatalogoConceptoEntity> conceptoOpt = catalogoConceptoRepository.findByTenantIdAndClave(tenantId, dto.getTipoDispositivo().name());
        if (conceptoOpt.isPresent() && Boolean.TRUE.equals(conceptoOpt.get().getActivo())) {
            costoUnitario = conceptoOpt.get().getMontoBase();
        } else if (costoUnitario == null) {
            costoUnitario = BigDecimal.ZERO;
        }

        BigDecimal montoTotal = costoUnitario.multiply(BigDecimal.valueOf(dto.getCantidad()));

        SolicitudDispositivoEntity entity = SolicitudDispositivoEntity.builder()
                .tenantId(tenantId)
                .casa(casa)
                .usuarioSolicitanteId(usuarioId)
                .tipoDispositivo(dto.getTipoDispositivo())
                .cantidad(dto.getCantidad())
                .costoUnitario(costoUnitario)
                .montoTotal(montoTotal)
                .motivo(dto.getMotivo())
                .estatus(EstatusSolicitudDispositivo.SOLICITADO)
                .createdBy(usuarioId)
                .build();

        SolicitudDispositivoEntity saved = solicitudRepository.save(entity);
        log.info("Paso 3/3 - Solicitud de tag/control registrada. id={}, montoTotal={}", saved.getId(), montoTotal);

        return toSolicitudDTO(saved);
    }

    @Override
    @Transactional
    public SolicitudDispositivoResponseDTO resolverSolicitudDispositivo(UUID id, AprobacionSolicitudDispositivoDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/3 - Resolviendo solicitud de dispositivo. id={}, aprobado={}", id, dto.getAprobado());

        SolicitudDispositivoEntity entity = solicitudRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_DISP_NOT_FOUND));

        if (Boolean.TRUE.equals(dto.getAprobado())) {
            entity.setEstatus(EstatusSolicitudDispositivo.APROBADO_PARA_PAGO);
            entity.setAprobadoPorUsuarioId(usuarioId);
            entity.setFechaAprobacion(OffsetDateTime.now());

            // Emitir cargo a la casa si tiene costo
            if (entity.getMontoTotal().compareTo(BigDecimal.ZERO) > 0) {
                String concepto = String.format("Solicitud de %d %s", entity.getCantidad(), entity.getTipoDispositivo());
                CargoCasaRequestDTO cargoDTO = new CargoCasaRequestDTO(
                        entity.getCasa().getId(),
                        TipoCargo.SOLICITUD_TAG,
                        entity.getId(),
                        concepto,
                        LocalDate.now().getYear(),
                        LocalDate.now().getMonthValue(),
                        entity.getMontoTotal(),
                        BigDecimal.ZERO,
                        LocalDate.now(),
                        LocalDate.now().plusDays(10)
                );
                CargoCasaResponseDTO cargo = cargoCasaService.emitirCargoIndividual(cargoDTO, tenantId, usuarioId);
                entity.setCargoCasaId(cargo.id());
            }
        } else {
            entity.setEstatus(EstatusSolicitudDispositivo.RECHAZADO);
            entity.setMotivo(dto.getMotivoRechazo());
        }

        entity.setUpdatedBy(usuarioId);
        SolicitudDispositivoEntity saved = solicitudRepository.save(entity);

        return toSolicitudDTO(saved);
    }

    @Override
    @Transactional
    public SolicitudDispositivoResponseDTO cancelarSolicitudDispositivo(UUID id, String motivo, String tenantId, UUID usuarioId, boolean puedeGestionarTodo) {
        log.debug("Cancelando solicitud de dispositivo. id={}, usuarioId={}, tenantId={}, puedeGestionarTodo={}",
                id, usuarioId, tenantId, puedeGestionarTodo);

        SolicitudDispositivoEntity entity = solicitudRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_DISP_NOT_FOUND));

        if (!puedeGestionarTodo && !entity.getUsuarioSolicitanteId().equals(usuarioId)) {
            throw new CondominioException(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED,
                    "No tienes permisos para cancelar una solicitud creada por otro usuario.");
        }

        if (entity.getEstatus() != EstatusSolicitudDispositivo.SOLICITADO) {
            throw new CondominioException(CondominioErrorCode.ERR_DISP_SOLICITUD_NO_CANCELABLE,
                    "Solo se pueden cancelar solicitudes en estatus SOLICITADO.");
        }

        entity.setEstatus(EstatusSolicitudDispositivo.CANCELADO);
        if (motivo != null && !motivo.isBlank()) {
            String motivoPrevio = entity.getMotivo() != null ? entity.getMotivo() + " | " : "";
            entity.setMotivo(motivoPrevio + "Cancelado: " + motivo.trim());
        }
        entity.setUpdatedBy(usuarioId);

        SolicitudDispositivoEntity saved = solicitudRepository.save(entity);
        log.info("Solicitud de dispositivo cancelada exitosamente. id={}, usuarioId={}", saved.getId(), usuarioId);

        return toSolicitudDTO(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AccesoDispositivoDTO> listarDispositivosPorCasa(UUID casaId, String tenantId, Pageable pageable) {
        return accesoRepository.findByTenantIdAndCasaId(tenantId, casaId, pageable)
                .map(this::toAccesoDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SolicitudDispositivoResponseDTO> listarSolicitudes(String tenantId, Pageable pageable) {
        return solicitudRepository.findByTenantId(tenantId, pageable)
                .map(this::toSolicitudDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SolicitudDispositivoResponseDTO> listarMisSolicitudes(String tenantId, UUID usuarioId, Pageable pageable) {
        return solicitudRepository.findByTenantIdAndUsuarioSolicitanteId(tenantId, usuarioId, pageable)
                .map(this::toSolicitudDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SolicitudDispositivoResponseDTO> listarSolicitudesPorCasa(UUID casaId, String tenantId, Pageable pageable) {
        return solicitudRepository.findByTenantIdAndCasaId(tenantId, casaId, pageable)
                .map(this::toSolicitudDTO);
    }

    private AccesoDispositivoDTO toAccesoDTO(AccesoDispositivoEntity entity) {
        return AccesoDispositivoDTO.builder()
                .id(entity.getId())
                .casaId(entity.getCasa() != null ? entity.getCasa().getId() : null)
                .numeroCasa(entity.getCasa() != null ? entity.getCasa().getNumeroIdentificador() : null)
                .tipoDispositivo(entity.getTipoDispositivo())
                .numeroSerieCodigo(entity.getNumeroSerieCodigo())
                .descripcionAsignacion(entity.getDescripcionAsignacion())
                .estatus(entity.getEstatus())
                .fechaEmision(entity.getFechaEmision())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private SolicitudDispositivoResponseDTO toSolicitudDTO(SolicitudDispositivoEntity entity) {
        return SolicitudDispositivoResponseDTO.builder()
                .id(entity.getId())
                .casaId(entity.getCasa() != null ? entity.getCasa().getId() : null)
                .numeroCasa(entity.getCasa() != null ? entity.getCasa().getNumeroIdentificador() : null)
                .usuarioSolicitanteId(entity.getUsuarioSolicitanteId())
                .tipoDispositivo(entity.getTipoDispositivo())
                .cantidad(entity.getCantidad())
                .costoUnitario(entity.getCostoUnitario())
                .montoTotal(entity.getMontoTotal())
                .motivo(entity.getMotivo())
                .estatus(entity.getEstatus())
                .cargoCasaId(entity.getCargoCasaId())
                .aprobadoPorUsuarioId(entity.getAprobadoPorUsuarioId())
                .fechaAprobacion(entity.getFechaAprobacion())
                .fechaEntrega(entity.getFechaEntrega())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
