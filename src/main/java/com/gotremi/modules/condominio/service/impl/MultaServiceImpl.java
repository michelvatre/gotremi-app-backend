package com.gotremi.modules.condominio.service.impl;

import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.CatalogoConceptoEntity;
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
import com.gotremi.modules.condominio.repository.CatalogoConceptoRepository;
import com.gotremi.modules.condominio.repository.MultaRepository;
import com.gotremi.modules.condominio.repository.UsuarioCasaRepository;
import com.gotremi.modules.condominio.service.CargoCasaService;
import com.gotremi.modules.condominio.service.MultaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class MultaServiceImpl implements MultaService {

    private static final int DIAS_VENCIMIENTO_DEFAULT = 15;
    private static final ZoneId ZONA_HORARIA_CONDOMINIO = ZoneId.of("America/Mexico_City");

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
    private final CatalogoConceptoRepository catalogoConceptoRepository;

    private record MultaReglasResueltas(
            CatalogoConceptoEntity concepto,
            String categoriaMulta,
            BigDecimal monto,
            LocalDate fechaVencimiento
    ) {}

    @Override
    @Transactional
    public MultaResponseDTO emitirMulta(MultaRequestDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/4 - Validando casa e infracción para multa. tenantId={}, casaId={}, conceptoId={}",
                tenantId, dto.getCasaId(), dto.getConceptoId());

        CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, dto.getCasaId())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        LocalDate hoy = LocalDate.now();
        MultaReglasResueltas reglas = resolverReglasMulta(
                tenantId,
                dto.getConceptoId(),
                null,
                dto.getCategoriaMulta(),
                dto.getMonto(),
                dto.getFechaVencimiento(),
                hoy
        );

        MultaEntity multa = MultaEntity.builder()
                .tenantId(tenantId)
                .casa(casa)
                .catalogoConcepto(reglas.concepto())
                .categoriaMulta(reglas.categoriaMulta())
                .motivo(dto.getMotivo().trim())
                .monto(reglas.monto())
                .fechaIncidencia(dto.getFechaIncidencia())
                .evidenciaImagenUrl(dto.getEvidenciaImagenUrl())
                .evidenciaDocumentoUrl(dto.getEvidenciaDocumentoUrl())
                .estatus(EstatusMulta.PENDIENTE_PAGO)
                .createdBy(usuarioId)
                .build();

        MultaEntity savedMulta = multaRepository.save(multa);

        log.debug("Paso 2/4 - Generando cuenta por cobrar automática (cargo MULTA) a la casa.");
        String conceptoCargo = String.format("Sanción / Multa [%s]: %s", reglas.categoriaMulta(), dto.getMotivo().trim());
        CargoCasaRequestDTO cargoDTO = new CargoCasaRequestDTO(
                casa.getId(),
                reglas.concepto() != null ? reglas.concepto().getId() : null,
                TipoCargo.MULTA,
                savedMulta.getId(),
                conceptoCargo,
                hoy.getYear(),
                hoy.getMonthValue(),
                reglas.monto(),
                BigDecimal.ZERO,
                hoy,
                reglas.fechaVencimiento(),
                dto.getEvidenciaImagenUrl()
        );

        CargoCasaResponseDTO cargo = cargoCasaService.emitirCargoIndividual(cargoDTO, tenantId, usuarioId);

        savedMulta.setCargoCasaId(cargo.id());
        if (cargo.estatus() == EstatusCargo.PAGADO) {
            savedMulta.setEstatus(EstatusMulta.PAGADA);
        }
        multaRepository.save(savedMulta);

        log.info("Paso 4/4 - Multa emitida y facturada exitosamente. id={}, cargoId={}, estatus={}",
                savedMulta.getId(), cargo.id(), savedMulta.getEstatus());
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

        Optional<CargoCasaEntity> cargoOpt = findCargoAsociado(multa, tenantId);
        if (cargoOpt.isPresent()) {
            CargoCasaEntity cargo = cargoOpt.get();
            if (cargo.getMontoPagado() != null && cargo.getMontoPagado().compareTo(BigDecimal.ZERO) > 0) {
                throw new CondominioException(CondominioErrorCode.ERR_MULT_YA_PAGADA);
            }
        }

        LocalDate fechaEmisionBase = cargoOpt.map(CargoCasaEntity::getFechaEmision).orElse(LocalDate.now());
        LocalDate fechaVencimientoFallback = dto.getFechaVencimiento() != null
                ? dto.getFechaVencimiento()
                : cargoOpt.map(CargoCasaEntity::getFechaVencimiento).orElse(null);

        MultaReglasResueltas reglas = resolverReglasMulta(
                tenantId,
                dto.getConceptoId(),
                multa.getCatalogoConcepto(),
                dto.getCategoriaMulta(),
                dto.getMonto(),
                fechaVencimientoFallback,
                fechaEmisionBase
        );

        if (cargoOpt.isPresent()) {
            CargoCasaEntity cargo = cargoOpt.get();
            String conceptoCargo = String.format("Sanción / Multa [%s]: %s", reglas.categoriaMulta(), dto.getMotivo().trim());
            cargo.setCatalogoConcepto(reglas.concepto());
            cargo.setConcepto(conceptoCargo);
            cargo.setMontoOriginal(reglas.monto());
            cargo.setMontoTotal(reglas.monto());
            cargo.setMontoPendiente(reglas.monto());
            cargo.setFechaVencimiento(reglas.fechaVencimiento());
            cargo.setEvidenciaUrl(dto.getEvidenciaImagenUrl());
            cargo.setUpdatedBy(usuarioId);
            cargoCasaRepository.save(cargo);

            actualizarTotalAdeudoCasa(multa.getCasa());
        }

        multa.setCatalogoConcepto(reglas.concepto());
        multa.setCategoriaMulta(reglas.categoriaMulta());
        multa.setMotivo(dto.getMotivo().trim());
        multa.setMonto(reglas.monto());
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
    public MultaResponseDTO obtenerMultaPorId(UUID id, String tenantId, UUID usuarioId, boolean esAdmin) {
        log.debug("Paso 1/2 - Consultando detalle de multa id={}, tenantId={}, esAdmin={}", id, tenantId, esAdmin);
        MultaEntity multa = multaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_MULT_NOT_FOUND));

        if (!esAdmin) {
            List<UUID> casasAprobadas = obtenerCasasAprobadasDeUsuario(tenantId, usuarioId);
            UUID multaCasaId = multa.getCasa() != null ? multa.getCasa().getId() : null;
            if (multaCasaId == null || !casasAprobadas.contains(multaCasaId)) {
                log.warn("Acceso denegado (anti-BOLA): usuarioId={} intentó consultar multa id={} de casaId={} en tenant={}",
                        usuarioId, id, multaCasaId, tenantId);
                throw new CondominioException(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED);
            }
        }

        log.info("Paso 2/2 - Detalle de multa recuperado exitosamente. id={}", id);
        return toDTO(multa);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MultaResponseDTO> listarMultas(MultaFiltroDTO filtro, String tenantId, Pageable pageable) {
        log.debug("Paso 1/2 - Listando multas administrativas con filtros avanzados. tenantId={}, casaId={}, estatus={}, campoFecha={}",
                tenantId,
                filtro != null ? filtro.casaId() : null,
                filtro != null ? filtro.estatus() : null,
                filtro != null ? filtro.campoFecha() : null);

        List<UUID> casaIds = (filtro != null && filtro.casaId() != null) ? List.of(filtro.casaId()) : null;
        Specification<MultaEntity> spec = construirSpecificationFiltros(tenantId, casaIds, filtro);

        Page<MultaResponseDTO> result = multaRepository.findAll(spec, pageable).map(this::toDTO);
        log.info("Paso 2/2 - Listado administrativo de multas recuperado. totalElementos={}", result.getTotalElements());
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MultaResponseDTO> listarMultasPorCasa(UUID casaId, String tenantId, Pageable pageable) {
        return multaRepository.findByTenantIdAndCasaId(tenantId, casaId, pageable)
                .map(this::toDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MultaResponseDTO> listarMisMultas(MultaFiltroDTO filtro, String tenantId, UUID usuarioId, Pageable pageable) {
        log.debug("Paso 1/3 - Resolviendo casas aprobadas del residente autenticado usuarioId={}, tenantId={}",
                usuarioId, tenantId);
        List<UUID> casasAprobadas = obtenerCasasAprobadasDeUsuario(tenantId, usuarioId);
        if (casasAprobadas.isEmpty()) {
            log.warn("El residente usuarioId={} no cuenta con casas aprobadas en tenant={}", usuarioId, tenantId);
            throw new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND);
        }

        log.debug("Paso 2/3 - Aplicando control anti-IDOR sobre filtro de vivienda y criterios de búsqueda.");
        List<UUID> casaIdsPermitidos;
        if (filtro != null && filtro.casaId() != null) {
            if (!casasAprobadas.contains(filtro.casaId())) {
                log.warn("Intento de acceso IDOR en /mis-multas: usuarioId={} solicitó casaId={} ajena en tenant={}",
                        usuarioId, filtro.casaId(), tenantId);
                throw new CondominioException(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED);
            }
            casaIdsPermitidos = List.of(filtro.casaId());
        } else {
            casaIdsPermitidos = casasAprobadas;
        }

        Specification<MultaEntity> spec = construirSpecificationFiltros(tenantId, casaIdsPermitidos, filtro);
        Page<MultaResponseDTO> result = multaRepository.findAll(spec, pageable).map(this::toDTO);
        log.info("Paso 3/3 - Multas del residente recuperadas exitosamente. usuarioId={}, casas={}, total={}",
                usuarioId, casaIdsPermitidos.size(), result.getTotalElements());
        return result;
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

    private List<UUID> obtenerCasasAprobadasDeUsuario(String tenantId, UUID usuarioId) {
        return usuarioCasaRepository.findByTenantIdAndUsuarioId(tenantId, usuarioId, Pageable.unpaged())
                .getContent()
                .stream()
                .filter(uc -> uc.getEstatusAprobacion() == EstatusAprobacion.APROBADO_ADMIN
                        || uc.getEstatusAprobacion() == EstatusAprobacion.APROBADO_DUENO)
                .map(UsuarioCasaEntity::getCasa)
                .filter(casa -> casa != null && casa.getId() != null)
                .map(CasaEntity::getId)
                .distinct()
                .toList();
    }

    private Specification<MultaEntity> construirSpecificationFiltros(
            String tenantId,
            List<UUID> casaIds,
            MultaFiltroDTO filtro) {

        OffsetDateTime fechaDesde = parseFechaFiltro(filtro != null ? filtro.fechaInicio() : null, false);
        OffsetDateTime fechaHasta = parseFechaFiltro(filtro != null ? filtro.fechaFin() : null, true);

        if (fechaDesde != null && fechaHasta != null && fechaDesde.isAfter(fechaHasta)) {
            log.warn("Rango de fechas inválido en filtro de multas: fechaInicio={} es posterior a fechaFin={}",
                    fechaDesde, fechaHasta);
            throw new CondominioException(CondominioErrorCode.ERR_MULT_DATOS_INVALIDOS);
        }

        String campoFecha = (filtro != null && "createdAt".equalsIgnoreCase(filtro.campoFecha()))
                ? "createdAt"
                : "fechaIncidencia";

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));

            if (casaIds != null && !casaIds.isEmpty()) {
                predicates.add(root.get("casa").get("id").in(casaIds));
            }

            if (filtro != null && filtro.estatus() != null) {
                predicates.add(cb.equal(root.get("estatus"), filtro.estatus()));
            }

            Join<MultaEntity, CatalogoConceptoEntity> conceptoJoin = null;
            if (filtro != null && filtro.categoriaMulta() != null && !filtro.categoriaMulta().isBlank()) {
                conceptoJoin = root.join("catalogoConcepto", JoinType.LEFT);
                String pattern = toLikePattern(filtro.categoriaMulta());
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("categoriaMulta")), pattern, '\\'),
                        cb.like(cb.lower(conceptoJoin.get("clave")), pattern, '\\'),
                        cb.like(cb.lower(conceptoJoin.get("nombre")), pattern, '\\')
                ));
            }

            if (filtro != null && filtro.search() != null && !filtro.search().isBlank()) {
                if (conceptoJoin == null) {
                    conceptoJoin = root.join("catalogoConcepto", JoinType.LEFT);
                }
                Join<MultaEntity, CasaEntity> casaJoin = root.join("casa", JoinType.INNER);
                String pattern = toLikePattern(filtro.search());
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("motivo")), pattern, '\\'),
                        cb.like(cb.lower(root.get("categoriaMulta")), pattern, '\\'),
                        cb.like(cb.lower(conceptoJoin.get("clave")), pattern, '\\'),
                        cb.like(cb.lower(conceptoJoin.get("nombre")), pattern, '\\'),
                        cb.like(cb.lower(casaJoin.get("numeroIdentificador")), pattern, '\\')
                ));
            }

            if (fechaDesde != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get(campoFecha), fechaDesde));
            }
            if (fechaHasta != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get(campoFecha), fechaHasta));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private String toLikePattern(String raw) {
        String escaped = raw.trim()
                .toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    private OffsetDateTime parseFechaFiltro(String valor, boolean esFinDia) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String trimmed = valor.trim();
        try {
            return OffsetDateTime.parse(trimmed);
        } catch (DateTimeParseException ignored) {
            // Intentar LocalDateTime sin zona horaria
        }
        try {
            return LocalDateTime.parse(trimmed).atZone(ZONA_HORARIA_CONDOMINIO).toOffsetDateTime();
        } catch (DateTimeParseException ignored) {
            // Intentar solo fecha LocalDate
        }
        try {
            LocalDate date = LocalDate.parse(trimmed);
            return esFinDia
                    ? date.atTime(LocalTime.MAX).atZone(ZONA_HORARIA_CONDOMINIO).toOffsetDateTime()
                    : date.atStartOfDay(ZONA_HORARIA_CONDOMINIO).toOffsetDateTime();
        } catch (DateTimeParseException ex) {
            log.warn("Formato de fecha/hora inválido en filtro de multas: valor='{}'", trimmed);
            throw new CondominioException(CondominioErrorCode.ERR_MULT_DATOS_INVALIDOS);
        }
    }

    private MultaReglasResueltas resolverReglasMulta(
            String tenantId,
            UUID conceptoIdSolicitado,
            CatalogoConceptoEntity conceptoExistente,
            String categoriaSolicitada,
            BigDecimal montoSolicitado,
            LocalDate fechaVencimientoSolicitada,
            LocalDate fechaEmisionBase) {

        CatalogoConceptoEntity concepto = conceptoExistente;
        if (conceptoIdSolicitado != null) {
            concepto = catalogoConceptoRepository.findByTenantIdAndId(tenantId, conceptoIdSolicitado)
                    .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CONCEPTO_NOT_FOUND));

            if (!Boolean.TRUE.equals(concepto.getActivo())) {
                throw new CondominioException(CondominioErrorCode.ERR_CONCEPTO_INACTIVO);
            }
            if (concepto.getTipoCargo() != TipoCargo.MULTA) {
                throw new CondominioException(CondominioErrorCode.ERR_MULT_CONCEPTO_NO_ES_MULTA);
            }
        }

        BigDecimal montoEfectivo;
        String categoriaEfectiva;
        LocalDate fechaVencimientoEfectiva;

        if (concepto != null) {
            // Regla antifraude / antidedazo: si el concepto es de monto fijo, se fuerza montoBase del catálogo
            if (!Boolean.TRUE.equals(concepto.getEsMontoEditable())) {
                montoEfectivo = concepto.getMontoBase();
            } else {
                montoEfectivo = (montoSolicitado != null && montoSolicitado.compareTo(BigDecimal.ZERO) > 0)
                        ? montoSolicitado
                        : concepto.getMontoBase();
            }
            categoriaEfectiva = (categoriaSolicitada != null && !categoriaSolicitada.isBlank())
                    ? categoriaSolicitada.trim()
                    : concepto.getClave();
            int diasVenc = concepto.getDiasParaVencimiento() != null
                    ? concepto.getDiasParaVencimiento()
                    : DIAS_VENCIMIENTO_DEFAULT;
            fechaVencimientoEfectiva = fechaVencimientoSolicitada != null
                    ? fechaVencimientoSolicitada
                    : fechaEmisionBase.plusDays(diasVenc);
        } else {
            if (categoriaSolicitada == null || categoriaSolicitada.isBlank()) {
                throw new CondominioException(CondominioErrorCode.ERR_MULT_DATOS_INVALIDOS);
            }
            categoriaEfectiva = categoriaSolicitada.trim();
            montoEfectivo = montoSolicitado;
            fechaVencimientoEfectiva = fechaVencimientoSolicitada != null
                    ? fechaVencimientoSolicitada
                    : fechaEmisionBase.plusDays(DIAS_VENCIMIENTO_DEFAULT);
        }

        if (montoEfectivo == null || montoEfectivo.compareTo(BigDecimal.ZERO) <= 0) {
            throw new CondominioException(CondominioErrorCode.ERR_MULT_DATOS_INVALIDOS);
        }

        if (fechaVencimientoEfectiva.isBefore(fechaEmisionBase)) {
            throw new CondominioException(CondominioErrorCode.ERR_CARGO_FECHA_INVALIDA);
        }

        return new MultaReglasResueltas(concepto, categoriaEfectiva, montoEfectivo, fechaVencimientoEfectiva);
    }

    static void sincronizarMultaPagadaSiAplica(MultaRepository multaRepository, CargoCasaEntity cargo, UUID usuarioId) {
        if (multaRepository == null || cargo == null
                || cargo.getTipoCargo() != TipoCargo.MULTA
                || cargo.getEstatus() != EstatusCargo.PAGADO
                || cargo.getIdReferencia() == null) {
            return;
        }
        multaRepository.findByTenantIdAndId(cargo.getTenantId(), cargo.getIdReferencia())
                .ifPresent(multa -> {
                    if (multa.getEstatus() == EstatusMulta.PENDIENTE_PAGO) {
                        multa.setEstatus(EstatusMulta.PAGADA);
                        multa.setUpdatedBy(usuarioId);
                        multaRepository.save(multa);
                    }
                });
    }

    private MultaResponseDTO toDTO(MultaEntity entity) {
        CatalogoConceptoEntity concepto = entity.getCatalogoConcepto();
        return MultaResponseDTO.builder()
                .id(entity.getId())
                .casaId(entity.getCasa() != null ? entity.getCasa().getId() : null)
                .numeroCasa(entity.getCasa() != null ? entity.getCasa().getNumeroIdentificador() : null)
                .conceptoId(concepto != null ? concepto.getId() : null)
                .conceptoClave(concepto != null ? concepto.getClave() : null)
                .conceptoNombre(concepto != null ? concepto.getNombre() : null)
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
