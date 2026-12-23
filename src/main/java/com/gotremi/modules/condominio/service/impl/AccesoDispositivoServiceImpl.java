package com.gotremi.modules.condominio.service.impl;

import com.gotremi.core.notification.dto.NotificationRequestDTO;
import com.gotremi.core.notification.dto.TipoNotificacion;
import com.gotremi.core.notification.service.NotificationService;
import com.gotremi.modules.condominio.dto.AccesoDispositivoDTO;
import com.gotremi.modules.condominio.dto.AprobacionSolicitudDispositivoDTO;
import com.gotremi.modules.condominio.dto.CargoCasaRequestDTO;
import com.gotremi.modules.condominio.dto.CargoCasaResponseDTO;
import com.gotremi.modules.condominio.dto.EntregaSolicitudDispositivoRequestDTO;
import com.gotremi.modules.condominio.dto.SolicitudDispositivoRequestDTO;
import com.gotremi.modules.condominio.dto.SolicitudDispositivoResponseDTO;
import com.gotremi.modules.condominio.entity.AccesoDispositivoEntity;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.CatalogoConceptoEntity;
import com.gotremi.modules.condominio.entity.SolicitudDispositivoEntity;
import com.gotremi.modules.condominio.enums.CodigoEventoNotificacion;
import com.gotremi.modules.condominio.enums.EstatusAprobacion;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.EstatusDispositivo;
import com.gotremi.modules.condominio.enums.EstatusSolicitudDispositivo;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.enums.TipoDispositivoAcceso;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.AccesoDispositivoRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.CatalogoConceptoRepository;
import com.gotremi.modules.condominio.repository.SolicitudDispositivoRepository;
import com.gotremi.modules.condominio.repository.UsuarioCasaRepository;
import com.gotremi.modules.condominio.service.AccesoDispositivoService;
import com.gotremi.modules.condominio.service.CargoCasaService;
import com.gotremi.modules.condominio.service.InventarioDispositivoService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AccesoDispositivoServiceImpl implements AccesoDispositivoService {

    private static final ZoneId ZONA_HORARIA_CONDOMINIO = ZoneId.of("America/Mexico_City");

    private static final List<EstatusAprobacion> ESTATUS_APROBADOS = List.of(
            EstatusAprobacion.APROBADO_ADMIN,
            EstatusAprobacion.APROBADO_DUENO
    );

    private final AccesoDispositivoRepository accesoRepository;
    private final SolicitudDispositivoRepository solicitudRepository;
    private final CasaRepository casaRepository;
    private final CargoCasaService cargoCasaService;
    private final CatalogoConceptoRepository catalogoConceptoRepository;
    private final UsuarioCasaRepository usuarioCasaRepository;
    private final NotificationService notificationService;
    private final InventarioDispositivoService inventarioDispositivoService;

    @Override
    @Transactional
    public AccesoDispositivoDTO asignarDispositivo(AccesoDispositivoDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/3 - Validando casa y unicidad de serie de dispositivo. tenantId={}, casaId={}, serie={}",
                tenantId, dto.getCasaId(), dto.getNumeroSerieCodigo());

        CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, dto.getCasaId())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        String codigoLimpio = normalizarCodigoSerie(dto.getNumeroSerieCodigo());
        if (accesoRepository.findByTenantIdAndNumeroSerieCodigoIgnoreCase(tenantId, codigoLimpio).isPresent()) {
            throw new CondominioException(CondominioErrorCode.ERR_DISP_DUPLICADO,
                    "El número de serie ya se encuentra asignado en este condominio: " + codigoLimpio + ".");
        }

        log.debug("Paso 2/3 - Persistiendo nuevo dispositivo físico para casa={}", casa.getNumeroIdentificador());
        AccesoDispositivoEntity entity = AccesoDispositivoEntity.builder()
                .tenantId(tenantId)
                .casa(casa)
                .tipoDispositivo(dto.getTipoDispositivo())
                .numeroSerieCodigo(codigoLimpio)
                .descripcionAsignacion(dto.getDescripcionAsignacion() != null ? dto.getDescripcionAsignacion().trim() : null)
                .estatus(dto.getEstatus() != null ? dto.getEstatus() : EstatusDispositivo.ACTIVO)
                .fechaEmision(dto.getFechaEmision() != null ? dto.getFechaEmision() : LocalDate.now())
                .createdBy(usuarioId)
                .build();

        AccesoDispositivoEntity saved = accesoRepository.save(entity);
        if (inventarioDispositivoService != null && !Boolean.FALSE.equals(dto.getDescontarInventario())) {
            UUID conceptoIdDescuento = resolverConceptoIdParaAsignacionDirecta(dto, tenantId);
            inventarioDispositivoService.descontarPorAsignacionDirecta(
                    tenantId, conceptoIdDescuento, saved.getId(), usuarioId);
        }
        log.info("Paso 3/3 - Dispositivo asignado exitosamente. id={}, serie={}", saved.getId(), saved.getNumeroSerieCodigo());

        return toAccesoDTO(saved);
    }

    @Override
    @Transactional
    public AccesoDispositivoDTO actualizarDispositivo(UUID id, AccesoDispositivoDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/3 - Localizando dispositivo para edición. id={}, tenantId={}", id, tenantId);

        AccesoDispositivoEntity entity = accesoRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_DISP_NOT_FOUND));

        String codigoLimpio = normalizarCodigoSerie(dto.getNumeroSerieCodigo());
        if (!codigoLimpio.equalsIgnoreCase(entity.getNumeroSerieCodigo())) {
            Optional<AccesoDispositivoEntity> existente = accesoRepository
                    .findByTenantIdAndNumeroSerieCodigoIgnoreCase(tenantId, codigoLimpio);
            if (existente.isPresent() && !existente.get().getId().equals(id)) {
                throw new CondominioException(CondominioErrorCode.ERR_DISP_DUPLICADO,
                        "El número de serie ya se encuentra asignado en este condominio: " + codigoLimpio + ".");
            }
        }

        log.debug("Paso 2/3 - Aplicando cambios al dispositivo. id={}, serie={}", id, codigoLimpio);
        if (dto.getCasaId() != null && (entity.getCasa() == null || !dto.getCasaId().equals(entity.getCasa().getId()))) {
            CasaEntity nuevaCasa = casaRepository.findByTenantIdAndId(tenantId, dto.getCasaId())
                    .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));
            entity.setCasa(nuevaCasa);
        }
        entity.setTipoDispositivo(dto.getTipoDispositivo());
        entity.setNumeroSerieCodigo(codigoLimpio);
        entity.setDescripcionAsignacion(dto.getDescripcionAsignacion() != null ? dto.getDescripcionAsignacion().trim() : null);
        if (dto.getEstatus() != null) {
            entity.setEstatus(dto.getEstatus());
        }
        if (dto.getFechaEmision() != null) {
            entity.setFechaEmision(dto.getFechaEmision());
        }
        entity.setUpdatedBy(usuarioId);

        AccesoDispositivoEntity saved = accesoRepository.save(entity);
        log.info("Paso 3/3 - Dispositivo actualizado exitosamente. id={}, estatus={}", saved.getId(), saved.getEstatus());

        return toAccesoDTO(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public AccesoDispositivoDTO obtenerDispositivoPorId(UUID id, String tenantId) {
        return obtenerDispositivoPorId(id, tenantId, null, true);
    }

    @Override
    @Transactional(readOnly = true)
    public AccesoDispositivoDTO obtenerDispositivoPorId(UUID id, String tenantId, UUID usuarioId, boolean esAdmin) {
        log.debug("Paso 1/2 - Consultando dispositivo por ID. id={}, tenantId={}, esAdmin={}", id, tenantId, esAdmin);
        AccesoDispositivoEntity entity = accesoRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_DISP_NOT_FOUND));

        UUID casaId = entity.getCasa() != null ? entity.getCasa().getId() : null;
        validarPertenenciaCasaSiNoAdmin(tenantId, usuarioId, casaId, esAdmin, "consultar dispositivo " + id);

        log.debug("Paso 2/2 - Dispositivo recuperado exitosamente. id={}", id);
        return toAccesoDTO(entity);
    }

    @Override
    @Transactional
    public void eliminarDispositivo(UUID id, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/2 - Eliminando dispositivo de acceso. id={}, tenantId={}, usuarioId={}", id, tenantId, usuarioId);
        AccesoDispositivoEntity entity = accesoRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_DISP_NOT_FOUND));

        accesoRepository.delete(entity);
        log.info("Paso 2/2 - Dispositivo de acceso eliminado exitosamente. id={}", id);
    }

    @Override
    @Transactional
    public AccesoDispositivoDTO actualizarEstatusDispositivo(UUID id, EstatusDispositivo estatus, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/2 - Actualizando estatus de dispositivo. id={}, estatus={}, tenantId={}", id, estatus, tenantId);

        AccesoDispositivoEntity entity = accesoRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_DISP_NOT_FOUND));

        entity.setEstatus(estatus);
        entity.setUpdatedBy(usuarioId);
        AccesoDispositivoEntity saved = accesoRepository.save(entity);

        log.info("Paso 2/2 - Estatus de dispositivo actualizado exitosamente. id={}, nuevoEstatus={}", id, estatus);
        return toAccesoDTO(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AccesoDispositivoDTO> listarDispositivosGlobal(
            String search,
            UUID casaId,
            TipoDispositivoAcceso tipoDispositivo,
            EstatusDispositivo estatus,
            String tenantId,
            Pageable pageable) {
        log.debug("Consultando listado global de dispositivos. tenantId={}, casaId={}, tipo={}, estatus={}, search={}",
                tenantId, casaId, tipoDispositivo, estatus, search);

        Specification<AccesoDispositivoEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));

            if (casaId != null) {
                predicates.add(cb.equal(root.get("casa").get("id"), casaId));
            }
            if (tipoDispositivo != null) {
                predicates.add(cb.equal(root.get("tipoDispositivo"), tipoDispositivo));
            }
            if (estatus != null) {
                predicates.add(cb.equal(root.get("estatus"), estatus));
            }
            if (search != null && !search.isBlank()) {
                String patron = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("numeroSerieCodigo")), patron),
                        cb.like(cb.lower(cb.coalesce(root.get("descripcionAsignacion"), "")), patron),
                        cb.like(cb.lower(root.get("casa").get("numeroIdentificador")), patron)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return accesoRepository.findAll(spec, pageable).map(this::toAccesoDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AccesoDispositivoDTO> listarDispositivosPorCasa(UUID casaId, String tenantId, Pageable pageable) {
        return listarDispositivosPorCasa(casaId, tenantId, null, true, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AccesoDispositivoDTO> listarDispositivosPorCasa(UUID casaId, String tenantId, UUID usuarioId, boolean esAdmin, Pageable pageable) {
        return listarDispositivosPorCasa(casaId, null, null, null, tenantId, usuarioId, esAdmin, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AccesoDispositivoDTO> listarDispositivosPorCasa(
            UUID casaId,
            TipoDispositivoAcceso tipoDispositivo,
            EstatusDispositivo estatus,
            String search,
            String tenantId,
            UUID usuarioId,
            boolean esAdmin,
            Pageable pageable) {
        log.debug("Paso 1/2 - Validando acceso a dispositivos de casa. casaId={}, tenantId={}, esAdmin={}, tipo={}, estatus={}",
                casaId, tenantId, esAdmin, tipoDispositivo, estatus);
        validarPertenenciaCasaSiNoAdmin(tenantId, usuarioId, casaId, esAdmin, "listar dispositivos de casa " + casaId);

        log.debug("Paso 2/2 - Consultando página de dispositivos filtrada para casaId={}", casaId);
        Specification<AccesoDispositivoEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));
            predicates.add(cb.equal(root.get("casa").get("id"), casaId));

            if (tipoDispositivo != null) {
                predicates.add(cb.equal(root.get("tipoDispositivo"), tipoDispositivo));
            }
            if (estatus != null) {
                predicates.add(cb.equal(root.get("estatus"), estatus));
            }
            if (search != null && !search.isBlank()) {
                String patron = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("numeroSerieCodigo")), patron),
                        cb.like(cb.lower(cb.coalesce(root.get("descripcionAsignacion"), "")), patron)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return accesoRepository.findAll(spec, pageable).map(this::toAccesoDTO);
    }

    @Override
    @Transactional
    public SolicitudDispositivoResponseDTO solicitarDispositivo(SolicitudDispositivoRequestDTO dto, String tenantId, UUID usuarioId) {
        return solicitarDispositivo(dto, tenantId, usuarioId, true);
    }

    @Override
    @Transactional
    public SolicitudDispositivoResponseDTO solicitarDispositivo(SolicitudDispositivoRequestDTO dto, String tenantId, UUID usuarioId, boolean esAdmin) {
        log.debug("Paso 1/4 - Validando vivienda, membresía y tarifas oficiales para solicitud. casaId={}, tipo={}, cantidad={}",
                dto.getCasaId(), dto.getTipoDispositivo(), dto.getCantidad());

        CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, dto.getCasaId())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        if (casa.getEstatus() != EstatusCasa.ACTIVA || Boolean.TRUE.equals(casa.getEsAreaComun())) {
            throw new CondominioException(CondominioErrorCode.ERR_CASA_INACTIVA,
                    "No se pueden solicitar dispositivos para unidades inactivas o áreas comunes.");
        }

        validarPertenenciaCasaSiNoAdmin(tenantId, usuarioId, casa.getId(), esAdmin, "solicitar dispositivo para casa " + casa.getId());

        log.debug("Paso 2/4 - Resolviendo concepto y tarifa oficial desde catálogo de conceptos (control antifraude).");
        Optional<CatalogoConceptoEntity> conceptoOpt = resolverConceptoOficialSolicitud(dto, tenantId, esAdmin);
        BigDecimal costoUnitario = conceptoOpt
                .map(c -> c.getMontoBase() != null ? c.getMontoBase() : BigDecimal.ZERO)
                .orElseGet(() -> dto.getCostoUnitario() != null ? dto.getCostoUnitario() : BigDecimal.ZERO);
        UUID conceptoIdResuelto = conceptoOpt.map(CatalogoConceptoEntity::getId).orElse(null);

        BigDecimal montoTotal = costoUnitario.multiply(BigDecimal.valueOf(dto.getCantidad()));

        log.debug("Paso 3/4 - Persistiendo solicitud de dispositivo en estatus SOLICITADO. montoTotal={}, conceptoId={}",
                montoTotal, conceptoIdResuelto);
        SolicitudDispositivoEntity entity = SolicitudDispositivoEntity.builder()
                .tenantId(tenantId)
                .casa(casa)
                .usuarioSolicitanteId(usuarioId)
                .tipoDispositivo(dto.getTipoDispositivo())
                .conceptoId(conceptoIdResuelto)
                .cantidad(dto.getCantidad())
                .costoUnitario(costoUnitario)
                .montoTotal(montoTotal)
                .motivo(dto.getMotivo() != null ? dto.getMotivo().trim() : null)
                .estatus(EstatusSolicitudDispositivo.SOLICITADO)
                .createdBy(usuarioId)
                .build();

        SolicitudDispositivoEntity saved = solicitudRepository.save(entity);
        if (inventarioDispositivoService != null) {
            inventarioDispositivoService.reservarStockPorSolicitud(
                    tenantId, saved.getConceptoId(), saved.getCantidad(), saved.getId(), usuarioId);
        }
        log.info("Paso 4/4 - Solicitud de tag/control registrada exitosamente. id={}, montoTotal={}", saved.getId(), montoTotal);

        notificarNuevaSolicitudDispositivo(saved, tenantId);
        return toSolicitudDTO(saved);
    }

    @Override
    @Transactional
    public SolicitudDispositivoResponseDTO resolverSolicitudDispositivo(UUID id, AprobacionSolicitudDispositivoDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/4 - Validando solicitud e idempotencia. id={}, aprobado={}", id, dto.getAprobado());

        SolicitudDispositivoEntity entity = solicitudRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_DISP_NOT_FOUND));

        if (entity.getEstatus() != EstatusSolicitudDispositivo.SOLICITADO) {
            log.warn("Fallo de idempotencia: Intento de resolver solicitud ya procesada. id={}, estatusActual={}",
                    id, entity.getEstatus());
            throw new CondominioException(CondominioErrorCode.ERR_DISP_SOLICITUD_YA_RESUELTA);
        }

        if (Boolean.TRUE.equals(dto.getAprobado())) {
            entity.setAprobadoPorUsuarioId(usuarioId);
            entity.setFechaAprobacion(OffsetDateTime.now());

            log.debug("Paso 2/4 - Solicitud aprobada; evaluando emisión de cargo por montoTotal={}", entity.getMontoTotal());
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
                entity.setEstatus(cargo.estatus() == EstatusCargo.PAGADO
                        ? EstatusSolicitudDispositivo.PAGADO
                        : EstatusSolicitudDispositivo.APROBADO_PARA_PAGO);
            } else {
                entity.setEstatus(EstatusSolicitudDispositivo.PAGADO);
            }
        } else {
            log.debug("Paso 2/4 - Solicitud rechazada por administración.");
            entity.setEstatus(EstatusSolicitudDispositivo.RECHAZADO);
            entity.setMotivo(dto.getMotivoRechazo() != null ? dto.getMotivoRechazo().trim() : null);
            if (inventarioDispositivoService != null) {
                inventarioDispositivoService.liberarReservaPorCancelacion(
                        tenantId, entity.getConceptoId(), entity.getCantidad(),
                        entity.getId(), usuarioId, dto.getMotivoRechazo());
            }
        }

        log.debug("Paso 3/4 - Persistiendo resolución de solicitud id={}", id);
        entity.setUpdatedBy(usuarioId);
        SolicitudDispositivoEntity saved = solicitudRepository.save(entity);
        log.info("Paso 4/4 - Solicitud resuelta exitosamente. id={}, nuevoEstatus={}", saved.getId(), saved.getEstatus());

        notificarResolucionSolicitudDispositivo(saved, dto, tenantId);
        return toSolicitudDTO(saved);
    }

    @Override
    @Transactional
    public SolicitudDispositivoResponseDTO entregarSolicitudDispositivo(
            UUID id,
            EntregaSolicitudDispositivoRequestDTO dto,
            String tenantId,
            UUID usuarioId) {
        log.debug("Paso 1/4 - Validando solicitud pagada para entrega física. id={}, tenantId={}", id, tenantId);

        SolicitudDispositivoEntity entity = solicitudRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_DISP_NOT_FOUND));

        if (entity.getEstatus() != EstatusSolicitudDispositivo.PAGADO) {
            throw new CondominioException(CondominioErrorCode.ERR_DISP_SOLICITUD_NO_ENTREGABLE);
        }

        List<String> codigos = (dto != null && dto.numerosSerieCodigo() != null)
                ? dto.numerosSerieCodigo()
                : List.of();

        if (codigos.size() > entity.getCantidad()) {
            throw new CondominioException(CondominioErrorCode.ERR_DISP_CODIGO_INVALIDO,
                    "La cantidad de series enviadas excede la cantidad aprobada en la solicitud.");
        }

        log.debug("Paso 2/4 - Pre-validando y registrando {} dispositivos físicos vinculados a la entrega.", codigos.size());
        Set<String> codigosEnLote = new HashSet<>();
        List<String> codigosLimpios = new ArrayList<>(codigos.size());
        Set<String> repetidosEnLote = new LinkedHashSet<>();
        Set<String> yaRegistrados = new LinkedHashSet<>();

        for (String rawCodigo : codigos) {
            String codigoLimpio = normalizarCodigoSerie(rawCodigo);
            if (!codigosEnLote.add(codigoLimpio.toLowerCase(Locale.ROOT))) {
                repetidosEnLote.add(codigoLimpio);
                continue;
            }
            codigosLimpios.add(codigoLimpio);
            if (accesoRepository.findByTenantIdAndNumeroSerieCodigoIgnoreCase(tenantId, codigoLimpio).isPresent()) {
                yaRegistrados.add(codigoLimpio);
            }
        }

        if (!repetidosEnLote.isEmpty()) {
            throw new CondominioException(CondominioErrorCode.ERR_DISP_DUPLICADO,
                    "Existen números de serie repetidos dentro de la entrega: "
                            + String.join(", ", repetidosEnLote) + ".");
        }
        if (!yaRegistrados.isEmpty()) {
            String mensaje = yaRegistrados.size() == 1
                    ? "El número de serie ya se encuentra asignado en este condominio: "
                            + yaRegistrados.iterator().next() + "."
                    : "Los siguientes números de serie ya se encuentran asignados en este condominio: "
                            + String.join(", ", yaRegistrados) + ".";
            throw new CondominioException(CondominioErrorCode.ERR_DISP_DUPLICADO, mensaje);
        }

        String descripcion = (dto != null && dto.descripcionAsignacion() != null && !dto.descripcionAsignacion().isBlank())
                ? dto.descripcionAsignacion().trim()
                : "Entregado desde solicitud #" + entity.getId().toString().substring(0, 8);

        for (String codigoLimpio : codigosLimpios) {
            AccesoDispositivoEntity dispositivo = AccesoDispositivoEntity.builder()
                    .tenantId(tenantId)
                    .casa(entity.getCasa())
                    .tipoDispositivo(entity.getTipoDispositivo())
                    .numeroSerieCodigo(codigoLimpio)
                    .descripcionAsignacion(descripcion)
                    .estatus(EstatusDispositivo.ACTIVO)
                    .fechaEmision(LocalDate.now())
                    .createdBy(usuarioId)
                    .build();
            accesoRepository.save(dispositivo);
        }

        log.debug("Paso 3/4 - Marcando solicitud como ENTREGADO y descontando inventario.");
        entity.setEstatus(EstatusSolicitudDispositivo.ENTREGADO);
        entity.setFechaEntrega(OffsetDateTime.now());
        entity.setUpdatedBy(usuarioId);
        SolicitudDispositivoEntity saved = solicitudRepository.save(entity);
        if (inventarioDispositivoService != null) {
            inventarioDispositivoService.consumirReservaPorEntrega(
                    tenantId, saved.getConceptoId(), saved.getCantidad(), saved.getId(), usuarioId);
        }

        log.info("Paso 4/4 - Entrega física de solicitud completada exitosamente. id={}, tagsCreados={}",
                saved.getId(), codigos.size());
        notificarEntregaSolicitudDispositivo(saved, codigos.size(), tenantId);
        return toSolicitudDTO(saved);
    }

    @Override
    @Transactional
    public SolicitudDispositivoResponseDTO cancelarSolicitudDispositivo(UUID id, String motivo, String tenantId, UUID usuarioId, boolean puedeGestionarTodo) {
        log.debug("Paso 1/3 - Validando cancelación de solicitud de dispositivo. id={}, usuarioId={}, tenantId={}, puedeGestionarTodo={}",
                id, usuarioId, tenantId, puedeGestionarTodo);

        SolicitudDispositivoEntity entity = solicitudRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_DISP_NOT_FOUND));

        if (!puedeGestionarTodo && !entity.getUsuarioSolicitanteId().equals(usuarioId)) {
            throw new CondominioException(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED,
                    "No tienes permisos para cancelar una solicitud creada por otro usuario.");
        }

        EstatusSolicitudDispositivo estatusActual = entity.getEstatus();
        if (estatusActual == EstatusSolicitudDispositivo.APROBADO_PARA_PAGO
                || estatusActual == EstatusSolicitudDispositivo.PAGADO) {
            if (!puedeGestionarTodo) {
                throw new CondominioException(CondominioErrorCode.ERR_DISP_SOLICITUD_NO_CANCELABLE,
                        "Solo un administrador puede cancelar una solicitud que ya fue aprobada o pagada.");
            }
        } else if (estatusActual != EstatusSolicitudDispositivo.SOLICITADO) {
            throw new CondominioException(CondominioErrorCode.ERR_DISP_SOLICITUD_NO_CANCELABLE,
                    "No se puede cancelar una solicitud en estatus " + estatusActual + ".");
        }

        log.debug("Paso 2/4 - Actualizando solicitud a CANCELADO. id={}, estatusPrevio={}", id, estatusActual);
        entity.setEstatus(EstatusSolicitudDispositivo.CANCELADO);
        if (motivo != null && !motivo.isBlank()) {
            String motivoPrevio = entity.getMotivo() != null ? entity.getMotivo() + " | " : "";
            entity.setMotivo(motivoPrevio + "Cancelado: " + motivo.trim());
        }
        entity.setUpdatedBy(usuarioId);

        SolicitudDispositivoEntity saved = solicitudRepository.save(entity);
        if (inventarioDispositivoService != null) {
            inventarioDispositivoService.liberarReservaPorCancelacion(
                    tenantId, saved.getConceptoId(), saved.getCantidad(), saved.getId(), usuarioId, motivo);
        }

        if (saved.getCargoCasaId() != null) {
            log.debug("Paso 3/4 - Cancelando cargo asociado cargoCasaId={} por cancelación de solicitud.",
                    saved.getCargoCasaId());
            String motivoCargo = (motivo != null && !motivo.isBlank())
                    ? "Cancelación de solicitud de dispositivo: " + motivo.trim()
                    : "Cancelación administrativa de solicitud de dispositivo";
            cargoCasaService.cancelarCargo(saved.getCargoCasaId(), tenantId, usuarioId, motivoCargo);
        }

        log.info("Paso 4/4 - Solicitud de dispositivo cancelada exitosamente. id={}, usuarioId={}, cargoCanceladoId={}",
                saved.getId(), usuarioId, saved.getCargoCasaId());

        notificarCancelacionSolicitudDispositivo(saved, motivo, tenantId, usuarioId);
        return toSolicitudDTO(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SolicitudDispositivoResponseDTO> listarSolicitudes(String tenantId, Pageable pageable) {
        return listarSolicitudes(null, null, null, null, tenantId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SolicitudDispositivoResponseDTO> listarSolicitudes(
            String search,
            UUID casaId,
            EstatusSolicitudDispositivo estatus,
            TipoDispositivoAcceso tipoDispositivo,
            String tenantId,
            Pageable pageable) {
        log.debug("Consultando bandeja de solicitudes de dispositivos. tenantId={}, casaId={}, estatus={}, tipo={}, search={}",
                tenantId, casaId, estatus, tipoDispositivo, search);

        Specification<SolicitudDispositivoEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));

            if (casaId != null) {
                predicates.add(cb.equal(root.get("casa").get("id"), casaId));
            }
            if (estatus != null) {
                predicates.add(cb.equal(root.get("estatus"), estatus));
            }
            if (tipoDispositivo != null) {
                predicates.add(cb.equal(root.get("tipoDispositivo"), tipoDispositivo));
            }
            if (search != null && !search.isBlank()) {
                String patron = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("casa").get("numeroIdentificador")), patron),
                        cb.like(cb.lower(cb.coalesce(root.get("motivo"), "")), patron)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return solicitudRepository.findAll(spec, pageable).map(this::toSolicitudDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SolicitudDispositivoResponseDTO> listarMisSolicitudes(String tenantId, UUID usuarioId, Pageable pageable) {
        return listarMisSolicitudes(null, null, null, null, null, null, tenantId, usuarioId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SolicitudDispositivoResponseDTO> listarMisSolicitudes(
            UUID casaId,
            TipoDispositivoAcceso tipoDispositivo,
            EstatusSolicitudDispositivo estatus,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String search,
            String tenantId,
            UUID usuarioId,
            Pageable pageable) {
        log.debug("Paso 1/2 - Validando rango de fechas y filtros para mis solicitudes. usuarioId={}, casaId={}, tipo={}, estatus={}",
                usuarioId, casaId, tipoDispositivo, estatus);

        if (fechaDesde != null && fechaHasta != null && fechaDesde.isAfter(fechaHasta)) {
            throw new CondominioException(CondominioErrorCode.ERR_CASA_DATOS_INVALIDOS,
                    "La fechaDesde no puede ser posterior a fechaHasta.");
        }

        Specification<SolicitudDispositivoEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));
            predicates.add(cb.equal(root.get("usuarioSolicitanteId"), usuarioId));

            if (casaId != null) {
                predicates.add(cb.equal(root.get("casa").get("id"), casaId));
            }
            if (tipoDispositivo != null) {
                predicates.add(cb.equal(root.get("tipoDispositivo"), tipoDispositivo));
            }
            if (estatus != null) {
                predicates.add(cb.equal(root.get("estatus"), estatus));
            }
            if (fechaDesde != null) {
                OffsetDateTime desde = fechaDesde.atStartOfDay(ZONA_HORARIA_CONDOMINIO).toOffsetDateTime();
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), desde));
            }
            if (fechaHasta != null) {
                OffsetDateTime hastaExclusivo = fechaHasta.plusDays(1).atStartOfDay(ZONA_HORARIA_CONDOMINIO).toOffsetDateTime();
                predicates.add(cb.lessThan(root.get("createdAt"), hastaExclusivo));
            }
            if (search != null && !search.isBlank()) {
                String patron = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("casa").get("numeroIdentificador")), patron),
                        cb.like(cb.lower(cb.coalesce(root.get("motivo"), "")), patron)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        log.debug("Paso 2/2 - Consultando mis solicitudes con filtros avanzados.");
        return solicitudRepository.findAll(spec, pageable).map(this::toSolicitudDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SolicitudDispositivoResponseDTO> listarSolicitudesPorCasa(UUID casaId, String tenantId, Pageable pageable) {
        return listarSolicitudesPorCasa(casaId, tenantId, null, true, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SolicitudDispositivoResponseDTO> listarSolicitudesPorCasa(UUID casaId, String tenantId, UUID usuarioId, boolean esAdmin, Pageable pageable) {
        log.debug("Paso 1/2 - Validando acceso a solicitudes de casa. casaId={}, tenantId={}, esAdmin={}",
                casaId, tenantId, esAdmin);
        validarPertenenciaCasaSiNoAdmin(tenantId, usuarioId, casaId, esAdmin, "listar solicitudes de casa " + casaId);

        log.debug("Paso 2/2 - Consultando página de solicitudes para casaId={}", casaId);
        return solicitudRepository.findByTenantIdAndCasaId(tenantId, casaId, pageable)
                .map(this::toSolicitudDTO);
    }

    /**
     * Sincroniza automáticamente una solicitud de dispositivo al estatus PAGADO cuando su
     * CargoCasa asociado (TipoCargo.SOLICITUD_TAG) queda totalmente liquidado.
     */
    public static void sincronizarSolicitudPagadaSiAplica(
            SolicitudDispositivoRepository solicitudRepository,
            CargoCasaEntity cargo,
            UUID usuarioId) {
        sincronizarSolicitudPagadaSiAplica(solicitudRepository, null, cargo, usuarioId);
    }

    /**
     * Sincroniza automáticamente una solicitud de dispositivo al estatus PAGADO cuando su
     * CargoCasa asociado (TipoCargo.SOLICITUD_TAG) queda totalmente liquidado y despacha
     * notificaciones en tiempo real a administradores y al residente solicitante.
     */
    public static void sincronizarSolicitudPagadaSiAplica(
            SolicitudDispositivoRepository solicitudRepository,
            NotificationService notificationService,
            CargoCasaEntity cargo,
            UUID usuarioId) {
        if (solicitudRepository == null || cargo == null
                || cargo.getTipoCargo() != TipoCargo.SOLICITUD_TAG
                || cargo.getEstatus() != EstatusCargo.PAGADO
                || cargo.getIdReferencia() == null) {
            return;
        }
        solicitudRepository.findByTenantIdAndId(cargo.getTenantId(), cargo.getIdReferencia())
                .ifPresent(solicitud -> {
                    if (solicitud.getEstatus() == EstatusSolicitudDispositivo.APROBADO_PARA_PAGO) {
                        solicitud.setEstatus(EstatusSolicitudDispositivo.PAGADO);
                        solicitud.setUpdatedBy(usuarioId);
                        SolicitudDispositivoEntity saved = solicitudRepository.save(solicitud);
                        notificarSolicitudPagada(notificationService, saved != null ? saved : solicitud, cargo);
                    }
                });
    }

    /**
     * Sincronización bidireccional: cuando un CargoCasa de tipo SOLICITUD_TAG es cancelado
     * desde el módulo financiero, cancela automáticamente la solicitud pendiente de entrega
     * y notifica al residente solicitante (ignora solicitudes ya ENTREGADAS, RECHAZADAS o CANCELADAS).
     */
    public static void sincronizarSolicitudCanceladaSiAplica(
            SolicitudDispositivoRepository solicitudRepository,
            NotificationService notificationService,
            CargoCasaEntity cargo,
            UUID usuarioId,
            String motivo) {
        sincronizarSolicitudCanceladaSiAplica(
                solicitudRepository, notificationService, null, cargo, usuarioId, motivo);
    }

    /**
     * Sincronización bidireccional: cuando un CargoCasa de tipo SOLICITUD_TAG es cancelado
     * desde el módulo financiero, cancela automáticamente la solicitud pendiente de entrega,
     * libera la reserva de inventario y notifica al residente solicitante.
     */
    public static void sincronizarSolicitudCanceladaSiAplica(
            SolicitudDispositivoRepository solicitudRepository,
            NotificationService notificationService,
            InventarioDispositivoService inventarioDispositivoService,
            CargoCasaEntity cargo,
            UUID usuarioId,
            String motivo) {
        if (solicitudRepository == null || cargo == null
                || cargo.getTipoCargo() != TipoCargo.SOLICITUD_TAG
                || cargo.getIdReferencia() == null) {
            return;
        }
        solicitudRepository.findByTenantIdAndId(cargo.getTenantId(), cargo.getIdReferencia())
                .ifPresent(solicitud -> {
                    if (solicitud.getEstatus() != EstatusSolicitudDispositivo.APROBADO_PARA_PAGO
                            && solicitud.getEstatus() != EstatusSolicitudDispositivo.PAGADO) {
                        return;
                    }
                    String motivoLimpio = (motivo != null && !motivo.isBlank()) ? motivo.trim() : null;
                    solicitud.setEstatus(EstatusSolicitudDispositivo.CANCELADO);
                    if (motivoLimpio != null) {
                        String motivoPrevio = solicitud.getMotivo() != null ? solicitud.getMotivo() + " | " : "";
                        solicitud.setMotivo(motivoPrevio + "Cancelado: " + motivoLimpio);
                    }
                    solicitud.setUpdatedBy(usuarioId);
                    SolicitudDispositivoEntity saved = solicitudRepository.save(solicitud);
                    SolicitudDispositivoEntity efectiva = saved != null ? saved : solicitud;

                    if (inventarioDispositivoService != null) {
                        String tenantInv = efectiva.getTenantId() != null ? efectiva.getTenantId() : cargo.getTenantId();
                        inventarioDispositivoService.liberarReservaPorCancelacion(
                                tenantInv,
                                efectiva.getConceptoId(),
                                efectiva.getCantidad() != null ? efectiva.getCantidad() : 0,
                                efectiva.getId(),
                                usuarioId,
                                motivoLimpio);
                    }

                    if (efectiva.getUsuarioSolicitanteId() != null && notificationService != null) {
                        String tenantId = efectiva.getTenantId() != null ? efectiva.getTenantId() : cargo.getTenantId();
                        String casaNumero = obtenerNumeroCasa(efectiva, cargo);
                        String tipoLabel = formatearTipoDispositivo(efectiva.getTipoDispositivo());
                        String contenidoBase = String.format(
                                "La administración canceló tu solicitud de %d %s para %s al cancelar el cargo asociado.",
                                efectiva.getCantidad(), tipoLabel, casaNumero);
                        String contenido = motivoLimpio != null ? contenidoBase + " Motivo: " + motivoLimpio : contenidoBase;

                        Map<String, Object> metadatos = construirMetadatosSolicitud(
                                efectiva, cargo, CodigoEventoNotificacion.SOLICITUD_DISPOSITIVO_CANCELADA,
                                "/accesos/mis-accesos", "Ver Mis Solicitudes");
                        if (motivoLimpio != null) {
                            metadatos.put("motivoCancelacion", motivoLimpio);
                        }

                        NotificationRequestDTO notif = NotificationRequestDTO.builder()
                                .titulo("Solicitud de dispositivo cancelada - " + casaNumero)
                                .contenido(contenido)
                                .tipo(TipoNotificacion.INFO.name())
                                .canal("WEBSOCKET")
                                .usuarioDestinoId(efectiva.getUsuarioSolicitanteId().toString())
                                .rolDestino(null)
                                .esBroadcast(false)
                                .metadatos(metadatos)
                                .build();

                        enviarNotificacionSegura(notificationService, tenantId, notif);
                    }
                });
    }

    private void notificarNuevaSolicitudDispositivo(SolicitudDispositivoEntity solicitud, String tenantId) {
        String casaNumero = obtenerNumeroCasa(solicitud, null);
        String tipoLabel = formatearTipoDispositivo(solicitud.getTipoDispositivo());
        String titulo = "Nueva solicitud de dispositivo - " + casaNumero;
        String contenido = String.format(
                "%s ha solicitado %d %s (total estimado: $%s MXN). Revisa la bandeja para aprobar o rechazar.",
                casaNumero,
                solicitud.getCantidad(),
                tipoLabel,
                solicitud.getMontoTotal() != null ? solicitud.getMontoTotal() : BigDecimal.ZERO
        );

        Map<String, Object> metadatos = construirMetadatosSolicitud(
                solicitud, null, CodigoEventoNotificacion.SOLICITUD_DISPOSITIVO_NUEVA,
                "/accesos/gestion?tab=solicitudes", "Ver Solicitudes");

        NotificationRequestDTO notif = NotificationRequestDTO.builder()
                .titulo(titulo)
                .contenido(contenido)
                .tipo(TipoNotificacion.SOLICITUD.name())
                .canal("WEBSOCKET")
                .usuarioDestinoId(null)
                .rolDestino("ADMIN")
                .esBroadcast(false)
                .metadatos(metadatos)
                .build();

        enviarNotificacionSegura(notificationService, tenantId, notif);
    }

    private void notificarResolucionSolicitudDispositivo(
            SolicitudDispositivoEntity solicitud,
            AprobacionSolicitudDispositivoDTO dto,
            String tenantId) {
        if (solicitud.getUsuarioSolicitanteId() == null) {
            return;
        }

        String casaNumero = obtenerNumeroCasa(solicitud, null);
        String tipoLabel = formatearTipoDispositivo(solicitud.getTipoDispositivo());
        boolean aprobada = Boolean.TRUE.equals(dto.getAprobado());

        if (aprobada) {
            boolean yaPagada = solicitud.getEstatus() == EstatusSolicitudDispositivo.PAGADO;
            String accionTexto = yaPagada ? "Ver Mis Accesos" : "Ir a Pagar";
            String accionUrl = (!yaPagada && solicitud.getCargoCasaId() != null)
                    ? "/cuentas/mi-cuenta?cargoId=" + solicitud.getCargoCasaId()
                    : "/accesos/mis-accesos";
            String titulo = "Solicitud de dispositivo aprobada - " + casaNumero;
            String contenido = yaPagada
                    ? String.format(
                            "Tu solicitud de %d %s para %s fue aprobada y está pagada/listada para entrega en administración.",
                            solicitud.getCantidad(), tipoLabel, casaNumero)
                    : String.format(
                            "Tu solicitud de %d %s para %s fue aprobada. Se generó un cargo por $%s MXN pendiente de pago.",
                            solicitud.getCantidad(), tipoLabel, casaNumero,
                            solicitud.getMontoTotal() != null ? solicitud.getMontoTotal() : BigDecimal.ZERO);

            Map<String, Object> metadatos = construirMetadatosSolicitud(
                    solicitud, null, CodigoEventoNotificacion.SOLICITUD_DISPOSITIVO_APROBADA,
                    accionUrl, accionTexto);

            NotificationRequestDTO notif = NotificationRequestDTO.builder()
                    .titulo(titulo)
                    .contenido(contenido)
                    .tipo(TipoNotificacion.SUCCESS.name())
                    .canal("WEBSOCKET")
                    .usuarioDestinoId(solicitud.getUsuarioSolicitanteId().toString())
                    .rolDestino(null)
                    .esBroadcast(false)
                    .metadatos(metadatos)
                    .build();

            enviarNotificacionSegura(notificationService, tenantId, notif);
        } else {
            String motivoRechazo = dto.getMotivoRechazo() != null && !dto.getMotivoRechazo().isBlank()
                    ? dto.getMotivoRechazo().trim()
                    : null;
            String titulo = "Solicitud de dispositivo rechazada - " + casaNumero;
            String contenido = String.format(
                    "Tu solicitud de %d %s para %s fue rechazada. Motivo: %s",
                    solicitud.getCantidad(), tipoLabel, casaNumero,
                    motivoRechazo != null ? motivoRechazo : "No especificado");

            Map<String, Object> metadatos = construirMetadatosSolicitud(
                    solicitud, null, CodigoEventoNotificacion.SOLICITUD_DISPOSITIVO_RECHAZADA,
                    "/accesos/mis-accesos", "Ver Mis Solicitudes");
            if (motivoRechazo != null) {
                metadatos.put("motivoRechazo", motivoRechazo);
            }

            NotificationRequestDTO notif = NotificationRequestDTO.builder()
                    .titulo(titulo)
                    .contenido(contenido)
                    .tipo(TipoNotificacion.ERROR.name())
                    .canal("WEBSOCKET")
                    .usuarioDestinoId(solicitud.getUsuarioSolicitanteId().toString())
                    .rolDestino(null)
                    .esBroadcast(false)
                    .metadatos(metadatos)
                    .build();

            enviarNotificacionSegura(notificationService, tenantId, notif);
        }
    }

    private void notificarCancelacionSolicitudDispositivo(
            SolicitudDispositivoEntity solicitud,
            String motivo,
            String tenantId,
            UUID usuarioEjecutorId) {
        boolean canceladaPorSolicitante = solicitud.getUsuarioSolicitanteId() != null
                && solicitud.getUsuarioSolicitanteId().equals(usuarioEjecutorId);

        if (!canceladaPorSolicitante && solicitud.getUsuarioSolicitanteId() == null) {
            return;
        }

        String casaNumero = obtenerNumeroCasa(solicitud, null);
        String tipoLabel = formatearTipoDispositivo(solicitud.getTipoDispositivo());
        String motivoLimpio = (motivo != null && !motivo.isBlank()) ? motivo.trim() : null;

        String accionUrl = canceladaPorSolicitante ? "/accesos/gestion?tab=solicitudes" : "/accesos/mis-accesos";
        String accionTexto = canceladaPorSolicitante ? "Ver Solicitudes" : "Ver Mis Solicitudes";
        String destinatarioId = canceladaPorSolicitante ? null : solicitud.getUsuarioSolicitanteId().toString();
        String rolDestino = canceladaPorSolicitante ? "ADMIN" : null;

        String titulo = "Solicitud de dispositivo cancelada - " + casaNumero;
        String baseContenido = canceladaPorSolicitante
                ? String.format("El residente de %s canceló su solicitud de %d %s.",
                        casaNumero, solicitud.getCantidad(), tipoLabel)
                : String.format("La administración canceló tu solicitud de %d %s para %s.",
                        solicitud.getCantidad(), tipoLabel, casaNumero);
        String contenido = motivoLimpio != null ? baseContenido + " Motivo: " + motivoLimpio : baseContenido;

        Map<String, Object> metadatos = construirMetadatosSolicitud(
                solicitud, null, CodigoEventoNotificacion.SOLICITUD_DISPOSITIVO_CANCELADA,
                accionUrl, accionTexto);
        if (motivoLimpio != null) {
            metadatos.put("motivoCancelacion", motivoLimpio);
        }

        NotificationRequestDTO notif = NotificationRequestDTO.builder()
                .titulo(titulo)
                .contenido(contenido)
                .tipo(TipoNotificacion.INFO.name())
                .canal("WEBSOCKET")
                .usuarioDestinoId(destinatarioId)
                .rolDestino(rolDestino)
                .esBroadcast(false)
                .metadatos(metadatos)
                .build();

        enviarNotificacionSegura(notificationService, tenantId, notif);
    }

    private void notificarEntregaSolicitudDispositivo(
            SolicitudDispositivoEntity solicitud,
            int dispositivosActivados,
            String tenantId) {
        if (solicitud.getUsuarioSolicitanteId() == null) {
            return;
        }

        String casaNumero = obtenerNumeroCasa(solicitud, null);
        String tipoLabel = formatearTipoDispositivo(solicitud.getTipoDispositivo());
        String titulo = "Dispositivos entregados y activados - " + casaNumero;
        String contenido = String.format(
                "Tu solicitud de %d %s para %s ha sido entregada (%d dispositivo(s) activado(s)).",
                solicitud.getCantidad(), tipoLabel, casaNumero, dispositivosActivados);

        Map<String, Object> metadatos = construirMetadatosSolicitud(
                solicitud, null, CodigoEventoNotificacion.SOLICITUD_DISPOSITIVO_ENTREGADA,
                "/accesos/mis-accesos", "Ver Mis Accesos");
        metadatos.put("dispositivosActivados", dispositivosActivados);

        NotificationRequestDTO notif = NotificationRequestDTO.builder()
                .titulo(titulo)
                .contenido(contenido)
                .tipo(TipoNotificacion.SUCCESS.name())
                .canal("WEBSOCKET")
                .usuarioDestinoId(solicitud.getUsuarioSolicitanteId().toString())
                .rolDestino(null)
                .esBroadcast(false)
                .metadatos(metadatos)
                .build();

        enviarNotificacionSegura(notificationService, tenantId, notif);
    }

    private static void notificarSolicitudPagada(
            NotificationService notificationService,
            SolicitudDispositivoEntity solicitud,
            CargoCasaEntity cargo) {
        if (notificationService == null || solicitud == null || cargo == null) {
            return;
        }

        String tenantId = solicitud.getTenantId() != null ? solicitud.getTenantId() : cargo.getTenantId();
        String casaNumero = obtenerNumeroCasa(solicitud, cargo);
        String tipoLabel = formatearTipoDispositivo(solicitud.getTipoDispositivo());
        BigDecimal montoTotal = solicitud.getMontoTotal() != null ? solicitud.getMontoTotal() : BigDecimal.ZERO;

        Map<String, Object> metaAdmin = construirMetadatosSolicitud(
                solicitud, cargo, CodigoEventoNotificacion.SOLICITUD_DISPOSITIVO_PAGADA,
                "/accesos/gestion?tab=solicitudes", "Gestionar Entrega");
        NotificationRequestDTO notifAdmin = NotificationRequestDTO.builder()
                .titulo("Solicitud pagada lista para entrega - " + casaNumero)
                .contenido(String.format(
                        "La solicitud de %d %s para %s ($%s MXN) ha sido pagada y está lista para entrega física.",
                        solicitud.getCantidad(), tipoLabel, casaNumero, montoTotal))
                .tipo(TipoNotificacion.PAYMENT.name())
                .canal("WEBSOCKET")
                .usuarioDestinoId(null)
                .rolDestino("ADMIN")
                .esBroadcast(false)
                .metadatos(metaAdmin)
                .build();
        enviarNotificacionSegura(notificationService, tenantId, notifAdmin);

        if (solicitud.getUsuarioSolicitanteId() != null) {
            Map<String, Object> metaResidente = construirMetadatosSolicitud(
                    solicitud, cargo, CodigoEventoNotificacion.SOLICITUD_DISPOSITIVO_PAGADA,
                    "/accesos/mis-accesos", "Ver Mis Accesos");
            NotificationRequestDTO notifResidente = NotificationRequestDTO.builder()
                    .titulo("Pago acreditado para tu dispositivo - " + casaNumero)
                    .contenido(String.format(
                            "El pago de tu solicitud de %d %s para %s ($%s MXN) fue acreditado. Puedes recoger tus dispositivos en administración.",
                            solicitud.getCantidad(), tipoLabel, casaNumero, montoTotal))
                    .tipo(TipoNotificacion.PAYMENT.name())
                    .canal("WEBSOCKET")
                    .usuarioDestinoId(solicitud.getUsuarioSolicitanteId().toString())
                    .rolDestino(null)
                    .esBroadcast(false)
                    .metadatos(metaResidente)
                    .build();
            enviarNotificacionSegura(notificationService, tenantId, notifResidente);
        }
    }

    private static Map<String, Object> construirMetadatosSolicitud(
            SolicitudDispositivoEntity solicitud,
            CargoCasaEntity cargo,
            CodigoEventoNotificacion codigoEvento,
            String accionUrl,
            String accionTexto) {
        Map<String, Object> metadatos = new HashMap<>();
        CasaEntity casaRef = solicitud.getCasa() != null ? solicitud.getCasa() : (cargo != null ? cargo.getCasa() : null);

        metadatos.put("codigoEvento", codigoEvento.name());
        metadatos.put("solicitudId", solicitud.getId() != null ? solicitud.getId().toString() : "");
        metadatos.put("casaId", casaRef != null && casaRef.getId() != null ? casaRef.getId().toString() : "");
        metadatos.put("casaNumero", obtenerNumeroCasa(solicitud, cargo));
        metadatos.put("tipoDispositivo", solicitud.getTipoDispositivo() != null ? solicitud.getTipoDispositivo().name() : "");
        metadatos.put("cantidad", solicitud.getCantidad());
        metadatos.put("montoTotal", solicitud.getMontoTotal() != null ? solicitud.getMontoTotal() : BigDecimal.ZERO);
        metadatos.put("estatus", solicitud.getEstatus() != null ? solicitud.getEstatus().name() : "");

        UUID cargoCasaId = solicitud.getCargoCasaId() != null
                ? solicitud.getCargoCasaId()
                : (cargo != null ? cargo.getId() : null);
        if (cargoCasaId != null) {
            metadatos.put("cargoCasaId", cargoCasaId.toString());
        }

        metadatos.put("accionUrl", accionUrl);
        metadatos.put("accionTexto", accionTexto);
        metadatos.put("accionTipo", "NAVIGATE");
        return metadatos;
    }

    private static String obtenerNumeroCasa(SolicitudDispositivoEntity solicitud, CargoCasaEntity cargo) {
        CasaEntity casaRef = solicitud != null && solicitud.getCasa() != null
                ? solicitud.getCasa()
                : (cargo != null ? cargo.getCasa() : null);
        return (casaRef != null && casaRef.getNumeroIdentificador() != null && !casaRef.getNumeroIdentificador().isBlank())
                ? casaRef.getNumeroIdentificador()
                : "Vivienda";
    }

    private static String formatearTipoDispositivo(TipoDispositivoAcceso tipo) {
        return tipo != null ? tipo.name().replace('_', ' ').toLowerCase(Locale.ROOT) : "dispositivo";
    }

    private static void enviarNotificacionSegura(
            NotificationService notificationService,
            String tenantId,
            NotificationRequestDTO notif) {
        if (notificationService == null || tenantId == null || tenantId.isBlank()) {
            return;
        }
        try {
            notificationService.sendNotification(notif, tenantId, "SYSTEM");
        } catch (Exception e) {
            log.warn("No se pudo despachar notificación de solicitud de dispositivo en tenant={}: {}",
                    tenantId, e.getMessage());
        }
    }

    private void validarPertenenciaCasaSiNoAdmin(String tenantId, UUID usuarioId, UUID casaId, boolean esAdmin, String accion) {
        if (esAdmin) {
            return;
        }
        if (usuarioId == null || casaId == null || usuarioCasaRepository == null) {
            throw new CondominioException(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED);
        }
        boolean autorizado = usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                tenantId, usuarioId, casaId, ESTATUS_APROBADOS);
        if (!autorizado) {
            log.warn("Bloqueo anti-IDOR/BOLA en Accesos: usuarioId={} intentó {} en casaId={}, tenant={}",
                    usuarioId, accion, casaId, tenantId);
            throw new CondominioException(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED);
        }
    }

    private String normalizarCodigoSerie(String rawCodigo) {
        if (rawCodigo == null || rawCodigo.trim().isEmpty()) {
            throw new CondominioException(CondominioErrorCode.ERR_DISP_CODIGO_INVALIDO);
        }
        return rawCodigo.trim();
    }

    /**
     * Resuelve de forma parametrizable y antifraude el concepto oficial (y su tarifa) de la solicitud:
     * 1) Si viene conceptoId, valida pertenencia al tenant, estado activo, tipoCargo SOLICITUD_TAG
     *    y habilitación para residente si quien solicita no es administrador.
     * 2) Si no viene conceptoId, busca en el catálogo por clave exacta del enum y alias comunes.
     */
    private Optional<CatalogoConceptoEntity> resolverConceptoOficialSolicitud(
            SolicitudDispositivoRequestDTO dto,
            String tenantId,
            boolean esAdmin) {
        if (dto.getConceptoId() != null) {
            CatalogoConceptoEntity concepto = catalogoConceptoRepository
                    .findByTenantIdAndId(tenantId, dto.getConceptoId())
                    .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CONCEPTO_NOT_FOUND));

            if (!Boolean.TRUE.equals(concepto.getActivo())) {
                throw new CondominioException(CondominioErrorCode.ERR_CONCEPTO_INACTIVO);
            }
            if (concepto.getTipoCargo() != TipoCargo.SOLICITUD_TAG) {
                throw new CondominioException(CondominioErrorCode.ERR_CASA_DATOS_INVALIDOS,
                        "El concepto seleccionado no corresponde a un dispositivo de acceso (SOLICITUD_TAG).");
            }
            if (!esAdmin && !Boolean.TRUE.equals(concepto.getPermiteSolicitudResidente())) {
                log.warn("Bloqueo de acceso a concepto no habilitado para residente: conceptoId={}, tenant={}",
                        concepto.getId(), tenantId);
                throw new CondominioException(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED,
                        "El concepto seleccionado no está habilitado para solicitud de residentes.");
            }
            return Optional.of(concepto);
        }

        for (String claveCandidata : obtenerClavesCandidatasCatalogo(dto.getTipoDispositivo())) {
            Optional<CatalogoConceptoEntity> conceptoOpt = catalogoConceptoRepository
                    .findByTenantIdAndClave(tenantId, claveCandidata);
            if (conceptoOpt.isPresent() && Boolean.TRUE.equals(conceptoOpt.get().getActivo())) {
                return conceptoOpt;
            }
        }

        return Optional.empty();
    }

    private UUID resolverConceptoIdParaAsignacionDirecta(AccesoDispositivoDTO dto, String tenantId) {
        if (dto.getConceptoId() != null) {
            return dto.getConceptoId();
        }
        if (catalogoConceptoRepository == null) {
            return null;
        }
        for (String claveCandidata : obtenerClavesCandidatasCatalogo(dto.getTipoDispositivo())) {
            Optional<CatalogoConceptoEntity> conceptoOpt = catalogoConceptoRepository
                    .findByTenantIdAndClave(tenantId, claveCandidata);
            if (conceptoOpt.isPresent() && Boolean.TRUE.equals(conceptoOpt.get().getActivo())) {
                return conceptoOpt.get().getId();
            }
        }
        return null;
    }

    private List<String> obtenerClavesCandidatasCatalogo(TipoDispositivoAcceso tipo) {
        if (tipo == null) {
            return List.of();
        }
        return switch (tipo) {
            case CONTROL_REMOTO_PORTON -> List.of("CONTROL_REMOTO_PORTON", "CONTROL_PORTON");
            case TAG_RFID_PEATONAL -> List.of("TAG_RFID_PEATONAL", "TAG_PEATONAL");
            case TAG_RFID_VEHICULAR -> List.of("TAG_RFID_VEHICULAR", "TAG_VEHICULAR");
            case TARJETA_NFC -> List.of("TARJETA_NFC", "NFC");
        };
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
                .conceptoId(entity.getConceptoId())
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
