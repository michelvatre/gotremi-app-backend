package com.gotremi.modules.condominio.service.impl;

import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.MultaEntity;
import com.gotremi.modules.condominio.entity.UsuarioCasaEntity;
import com.gotremi.modules.condominio.enums.EstatusAprobacion;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.EstatusMulta;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.MultaRepository;
import com.gotremi.modules.condominio.repository.UsuarioCasaRepository;
import com.gotremi.modules.condominio.service.CargoCasaService;
import com.gotremi.modules.condominio.service.MultaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class MultaServiceImpl implements MultaService {

    private static final List<EstatusCargo> ESTATUS_PENDIENTES = List.of(
            EstatusCargo.PENDIENTE,
            EstatusCargo.PAGADO_PARCIAL,
            EstatusCargo.VENCIDO
    );

    private final MultaRepository multaRepository;
    private final CasaRepository casaRepository;
    private final CargoCasaRepository cargoCasaRepository;
    private final CargoCasaService cargoCasaService;
    private final UsuarioCasaRepository usuarioCasaRepository;

    @Override
    @Transactional
    public MultaResponseDTO emitirMulta(MultaRequestDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/4 - Validando casa e infracción para multa. tenantId={}, casaId={}, monto={}",
                tenantId, dto.getCasaId(), dto.getMonto());

        CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, dto.getCasaId())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        if (dto.getMonto().compareTo(BigDecimal.ZERO) <= 0) {
            throw new CondominioException(CondominioErrorCode.ERR_MULT_DATOS_INVALIDOS);
        }

        MultaEntity multa = MultaEntity.builder()
                .tenantId(tenantId)
                .casa(casa)
                .categoriaMulta(dto.getCategoriaMulta().trim())
                .motivo(dto.getMotivo().trim())
                .monto(dto.getMonto())
                .fechaIncidencia(dto.getFechaIncidencia())
                .evidenciaImagenUrl(dto.getEvidenciaImagenUrl())
                .evidenciaDocumentoUrl(dto.getEvidenciaDocumentoUrl())
                .estatus(EstatusMulta.PENDIENTE_PAGO)
                .createdBy(usuarioId)
                .build();

        MultaEntity savedMulta = multaRepository.save(multa);

        log.debug("Paso 2/4 - Generando cuenta por cobrar automática (cargo MULTA) a la casa.");
        String concepto = String.format("Sanción / Multa [%s]: %s", dto.getCategoriaMulta(), dto.getMotivo());
        CargoCasaRequestDTO cargoDTO = new CargoCasaRequestDTO(
                casa.getId(),
                null,
                TipoCargo.MULTA,
                savedMulta.getId(),
                concepto,
                LocalDate.now().getYear(),
                LocalDate.now().getMonthValue(),
                dto.getMonto(),
                BigDecimal.ZERO,
                LocalDate.now(),
                LocalDate.now().plusDays(15),
                dto.getEvidenciaImagenUrl()
        );

        CargoCasaResponseDTO cargo = cargoCasaService.emitirCargoIndividual(cargoDTO, tenantId, usuarioId);

        savedMulta.setCargoCasaId(cargo.id());
        multaRepository.save(savedMulta);

        log.info("Paso 4/4 - Multa emitida y facturada exitosamente. id={}, cargoId={}", savedMulta.getId(), cargo.id());
        return toDTO(savedMulta);
    }

    @Override
    @Transactional
    public MultaResponseDTO actualizarMulta(UUID id, MultaActualizacionRequestDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Actualizando multa id={}, tenantId={}", id, tenantId);

        MultaEntity multa = multaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_MULT_NOT_FOUND));

        if (multa.getEstatus() == EstatusMulta.CANCELADA || multa.getEstatus() == EstatusMulta.CONDONADA) {
            throw new CondominioException(CondominioErrorCode.ERR_MULT_YA_CANCELADA);
        }

        if (dto.getMonto().compareTo(BigDecimal.ZERO) <= 0) {
            throw new CondominioException(CondominioErrorCode.ERR_MULT_DATOS_INVALIDOS);
        }

        Optional<CargoCasaEntity> cargoOpt = findCargoAsociado(multa, tenantId);

        if (cargoOpt.isPresent()) {
            CargoCasaEntity cargo = cargoOpt.get();
            if (cargo.getMontoPagado() != null && cargo.getMontoPagado().compareTo(BigDecimal.ZERO) > 0) {
                throw new CondominioException(CondominioErrorCode.ERR_MULT_YA_PAGADA);
            }

            String concepto = String.format("Sanción / Multa [%s]: %s", dto.getCategoriaMulta(), dto.getMotivo());
            cargo.setConcepto(concepto);
            cargo.setMontoOriginal(dto.getMonto());
            cargo.setMontoTotal(dto.getMonto());
            cargo.setMontoPendiente(dto.getMonto());
            cargo.setUpdatedBy(usuarioId);
            cargoCasaRepository.save(cargo);

            actualizarTotalAdeudoCasa(multa.getCasa());
        }

        multa.setCategoriaMulta(dto.getCategoriaMulta().trim());
        multa.setMotivo(dto.getMotivo().trim());
        multa.setMonto(dto.getMonto());
        multa.setFechaIncidencia(dto.getFechaIncidencia());
        multa.setEvidenciaImagenUrl(dto.getEvidenciaImagenUrl());
        multa.setEvidenciaDocumentoUrl(dto.getEvidenciaDocumentoUrl());
        multa.setUpdatedBy(usuarioId);

        MultaEntity saved = multaRepository.save(multa);
        log.info("Multa actualizada exitosamente. id={}", saved.getId());

        return toDTO(saved);
    }

    @Override
    @Transactional
    public MultaResponseDTO cancelarMulta(UUID id, MultaCancelacionRequestDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Cancelando/condonando multa id={}, tenantId={}", id, tenantId);

        MultaEntity multa = multaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_MULT_NOT_FOUND));

        if (multa.getEstatus() == EstatusMulta.CANCELADA || multa.getEstatus() == EstatusMulta.CONDONADA) {
            throw new CondominioException(CondominioErrorCode.ERR_MULT_YA_CANCELADA);
        }

        Optional<CargoCasaEntity> cargoOpt = findCargoAsociado(multa, tenantId);

        if (cargoOpt.isPresent()) {
            CargoCasaEntity cargo = cargoOpt.get();
            if (cargo.getId() != null && cargoCasaService != null) {
                cargoCasaService.cancelarCargo(cargo.getId(), tenantId, usuarioId, dto.getMotivoCancelacion().trim());
            }
            cargo.setEstatus(EstatusCargo.CANCELADO);
            cargo.setMontoPendiente(BigDecimal.ZERO);
            cargo.setUpdatedBy(usuarioId);
            cargoCasaRepository.save(cargo);

            actualizarTotalAdeudoCasa(multa.getCasa());
        }

        multa.setEstatus(EstatusMulta.CANCELADA);
        multa.setMotivoCancelacion(dto.getMotivoCancelacion().trim());
        multa.setFechaCancelacion(OffsetDateTime.now());
        multa.setCanceladoPorUsuarioId(usuarioId);
        multa.setUpdatedBy(usuarioId);

        MultaEntity saved = multaRepository.save(multa);
        log.info("Multa cancelada exitosamente. id={}, motivo={}", saved.getId(), dto.getMotivoCancelacion());

        return toDTO(saved);
    }

    @Override
    @Transactional
    public void eliminarMulta(UUID id, String tenantId, UUID usuarioId) {
        log.debug("Eliminando multa id={}, tenantId={}", id, tenantId);

        MultaEntity multa = multaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_MULT_NOT_FOUND));

        Optional<CargoCasaEntity> cargoOpt = findCargoAsociado(multa, tenantId);

        if (cargoOpt.isPresent()) {
            CargoCasaEntity cargo = cargoOpt.get();
            if (cargo.getMontoPagado() != null && cargo.getMontoPagado().compareTo(BigDecimal.ZERO) > 0) {
                throw new CondominioException(CondominioErrorCode.ERR_MULT_YA_PAGADA);
            }
            cargoCasaRepository.delete(cargo);
            actualizarTotalAdeudoCasa(multa.getCasa());
        }

        multaRepository.delete(multa);
        log.info("Multa eliminada exitosamente. id={}", id);
    }

    @Override
    @Transactional(readOnly = true)
    public MultaResponseDTO obtenerMultaPorId(UUID id, String tenantId) {
        MultaEntity multa = multaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_MULT_NOT_FOUND));
        return toDTO(multa);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MultaResponseDTO> listarMultas(UUID casaId, EstatusMulta estatus, String categoriaMulta, String tenantId, Pageable pageable) {
        log.debug("Listando multas con filtros. tenantId={}, casaId={}, estatus={}, categoria={}",
                tenantId, casaId, estatus, categoriaMulta);
        return multaRepository.findConFiltros(tenantId, casaId, estatus, categoriaMulta, pageable)
                .map(this::toDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MultaResponseDTO> listarMultasPorCasa(UUID casaId, String tenantId, Pageable pageable) {
        return multaRepository.findByTenantIdAndCasaId(tenantId, casaId, pageable)
                .map(this::toDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MultaResponseDTO> listarMisMultas(String tenantId, UUID usuarioId, Pageable pageable) {
        log.debug("Listando multas del residente autenticado usuarioId={}, tenantId={}", usuarioId, tenantId);
        UUID casaId = obtenerCasaIdDeUsuario(tenantId, usuarioId);
        return multaRepository.findByTenantIdAndCasaId(tenantId, casaId, pageable)
                .map(this::toDTO);
    }

    private Optional<CargoCasaEntity> findCargoAsociado(MultaEntity multa, String tenantId) {
        if (multa.getCargoCasaId() != null) {
            Optional<CargoCasaEntity> cargo = cargoCasaRepository.findByTenantIdAndId(tenantId, multa.getCargoCasaId());
            if (cargo.isPresent()) return cargo;
        }
        return cargoCasaRepository.findByTenantIdAndTipoCargoAndIdReferencia(tenantId, TipoCargo.MULTA, multa.getId());
    }

    private void actualizarTotalAdeudoCasa(CasaEntity casa) {
        if (casa == null) return;
        BigDecimal totalAdeudo = cargoCasaRepository.sumMontoPendientePorCasa(
                casa.getTenantId(),
                casa.getId(),
                ESTATUS_PENDIENTES
        );
        casa.setTotalAdeudo(totalAdeudo != null ? totalAdeudo : BigDecimal.ZERO);
        casaRepository.save(casa);
    }

    private UUID obtenerCasaIdDeUsuario(String tenantId, UUID usuarioId) {
        return usuarioCasaRepository.findByTenantIdAndUsuarioId(tenantId, usuarioId, Pageable.unpaged())
                .getContent()
                .stream()
                .filter(uc -> uc.getEstatusAprobacion() == EstatusAprobacion.APROBADO_ADMIN || uc.getEstatusAprobacion() == EstatusAprobacion.APROBADO_DUENO)
                .map(UsuarioCasaEntity::getCasa)
                .map(CasaEntity::getId)
                .findFirst()
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));
    }

    private MultaResponseDTO toDTO(MultaEntity entity) {
        return MultaResponseDTO.builder()
                .id(entity.getId())
                .casaId(entity.getCasa() != null ? entity.getCasa().getId() : null)
                .numeroCasa(entity.getCasa() != null ? entity.getCasa().getNumeroIdentificador() : null)
                .categoriaMulta(entity.getCategoriaMulta())
                .motivo(entity.getMotivo())
                .monto(entity.getMonto())
                .fechaIncidencia(entity.getFechaIncidencia())
                .evidenciaImagenUrl(entity.getEvidenciaImagenUrl())
                .evidenciaDocumentoUrl(entity.getEvidenciaDocumentoUrl())
                .cargoCasaId(entity.getCargoCasaId())
                .estatus(entity.getEstatus() != null ? entity.getEstatus().name() : EstatusMulta.PENDIENTE_PAGO.name())
                .motivoCancelacion(entity.getMotivoCancelacion())
                .fechaCancelacion(entity.getFechaCancelacion())
                .canceladoPorUsuarioId(entity.getCanceladoPorUsuarioId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
