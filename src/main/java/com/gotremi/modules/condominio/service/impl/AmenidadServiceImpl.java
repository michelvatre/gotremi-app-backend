package com.gotremi.modules.condominio.service.impl;

import com.gotremi.core.notification.dto.NotificationRequestDTO;
import com.gotremi.core.notification.dto.TipoNotificacion;
import com.gotremi.core.notification.service.NotificationService;
import com.gotremi.modules.condominio.dto.AmenidadDTO;
import com.gotremi.modules.condominio.dto.AprobacionReservaDTO;
import com.gotremi.modules.condominio.dto.CargoCasaRequestDTO;
import com.gotremi.modules.condominio.dto.CargoCasaResponseDTO;
import com.gotremi.modules.condominio.dto.ReservaAmenidadRequestDTO;
import com.gotremi.modules.condominio.dto.ReservaAmenidadResponseDTO;
import com.gotremi.modules.condominio.entity.AmenidadEntity;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.ReservaAmenidadEntity;
import com.gotremi.modules.condominio.enums.CodigoEventoNotificacion;
import com.gotremi.modules.condominio.enums.EstatusAprobacion;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.EstatusReserva;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.AmenidadRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.ReservaAmenidadRepository;
import com.gotremi.modules.condominio.repository.UsuarioCasaRepository;
import com.gotremi.modules.condominio.service.AmenidadService;
import com.gotremi.modules.condominio.service.CargoCasaService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.core.TypedPropertyPath;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AmenidadServiceImpl implements AmenidadService {

    private static final ZoneId ZONA_HORARIA_CONDOMINIO = ZoneId.of("America/Mexico_City");

    private static final List<EstatusAprobacion> ESTATUS_APROBADOS = List.of(
            EstatusAprobacion.APROBADO_ADMIN,
            EstatusAprobacion.APROBADO_DUENO
    );

    private static final Set<EstatusReserva> ESTATUS_CANCELADOS_RECHAZADOS = Set.of(
            EstatusReserva.CANCELADA,
            EstatusReserva.RECHAZADA
    );

    private final AmenidadRepository amenidadRepository;
    private final ReservaAmenidadRepository reservaRepository;
    private final CasaRepository casaRepository;
    private final CargoCasaService cargoCasaService;
    private final UsuarioCasaRepository usuarioCasaRepository;
    private final NotificationService notificationService;

    @Override
    @Transactional
    public AmenidadDTO crearAmenidad(AmenidadDTO dto, String tenantId, UUID usuarioId) {
        String nombreLimpio = dto.getNombre().trim();
        log.debug("Paso 1/2 - Validando nombre único y creando nueva amenidad. tenantId={}, nombre={}",
                tenantId, nombreLimpio);

        if (amenidadRepository.existsByTenantIdAndNombreIgnoreCase(tenantId, nombreLimpio)) {
            throw new CondominioException(CondominioErrorCode.ERR_AMEN_DUPLICADA);
        }

        AmenidadEntity entity = AmenidadEntity.builder()
                .tenantId(tenantId)
                .nombre(nombreLimpio)
                .descripcion(dto.getDescripcion() != null ? dto.getDescripcion().trim() : null)
                .costoReserva(dto.getCostoReserva() != null ? dto.getCostoReserva() : BigDecimal.ZERO)
                .depositoGarantia(dto.getDepositoGarantia() != null ? dto.getDepositoGarantia() : BigDecimal.ZERO)
                .capacidadMaximaPersonas(dto.getCapacidadMaximaPersonas())
                .reglamentoPdfUrl(dto.getReglamentoPdfUrl())
                .activo(dto.getActivo() != null ? dto.getActivo() : true)
                .createdBy(usuarioId)
                .build();

        AmenidadEntity saved = amenidadRepository.save(entity);
        log.info("Paso 2/2 - Amenidad creada exitosamente. id={}, tenantId={}", saved.getId(), tenantId);

        return toAmenidadDTO(saved);
    }

    @Override
    @Transactional
    public AmenidadDTO actualizarAmenidad(UUID id, AmenidadDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/3 - Buscando amenidad para actualización. id={}, tenantId={}", id, tenantId);
        AmenidadEntity entity = amenidadRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AMEN_NOT_FOUND));

        String nombreLimpio = dto.getNombre().trim();
        if (amenidadRepository.existsByTenantIdAndNombreIgnoreCaseAndIdNot(tenantId, nombreLimpio, id)) {
            throw new CondominioException(CondominioErrorCode.ERR_AMEN_DUPLICADA);
        }

        log.debug("Paso 2/3 - Aplicando cambios a amenidad {}", entity.getNombre());
        entity.setNombre(nombreLimpio);
        entity.setDescripcion(dto.getDescripcion() != null ? dto.getDescripcion().trim() : null);
        if (dto.getCostoReserva() != null) {
            entity.setCostoReserva(dto.getCostoReserva());
        }
        if (dto.getDepositoGarantia() != null) {
            entity.setDepositoGarantia(dto.getDepositoGarantia());
        }
        entity.setCapacidadMaximaPersonas(dto.getCapacidadMaximaPersonas());
        entity.setReglamentoPdfUrl(dto.getReglamentoPdfUrl());
        if (dto.getActivo() != null) {
            entity.setActivo(dto.getActivo());
        }
        entity.setUpdatedBy(usuarioId);

        AmenidadEntity updated = amenidadRepository.save(entity);
        log.info("Paso 3/3 - Amenidad actualizada exitosamente. id={}, tenantId={}", updated.getId(), tenantId);

        return toAmenidadDTO(updated);
    }

    @Override
    @Transactional
    public void eliminarAmenidad(UUID id, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/3 - Buscando amenidad para baja. id={}, tenantId={}", id, tenantId);
        AmenidadEntity entity = amenidadRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AMEN_NOT_FOUND));

        log.debug("Paso 2/3 - Verificando que no existan reservaciones vigentes futuras para amenidadId={}", id);
        LocalDate hoy = LocalDate.now(ZONA_HORARIA_CONDOMINIO);
        if (reservaRepository.existsByTenantIdAndAmenidadIdAndFechaEventoGreaterThanEqualAndEstatusNotIn(
                tenantId, id, hoy, ESTATUS_CANCELADOS_RECHAZADOS)) {
            throw new CondominioException(CondominioErrorCode.ERR_AMEN_TIENE_RESERVAS_ACTIVAS);
        }

        entity.setActivo(false);
        entity.setUpdatedBy(usuarioId);
        amenidadRepository.save(entity);
        log.info("Paso 3/3 - Amenidad desactivada lógicamente. id={}, tenantId={}", id, tenantId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AmenidadDTO> listarAmenidadesActivas(String tenantId) {
        return listarAmenidades(true, null, tenantId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AmenidadDTO> listarAmenidades(Boolean soloActivas, String search, String tenantId) {
        log.debug("Consultando catálogo de amenidades. tenantId={}, soloActivas={}, search={}",
                tenantId, soloActivas, search);

        Specification<AmenidadEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));
            if (Boolean.TRUE.equals(soloActivas)) {
                predicates.add(cb.isTrue(root.get("activo")));
            }
            if (search != null && !search.isBlank()) {
                String patron = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("nombre")), patron),
                        cb.like(cb.lower(cb.coalesce(root.get("descripcion"), "")), patron)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return amenidadRepository.findAll(spec, Sort.by(Sort.Direction.ASC, TypedPropertyPath.of(AmenidadEntity::getNombre))).stream()
                .map(this::toAmenidadDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AmenidadDTO> listarAmenidadesPaginado(String tenantId, Pageable pageable) {
        return amenidadRepository.findByTenantId(tenantId, pageable).map(this::toAmenidadDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public AmenidadDTO obtenerAmenidadPorId(UUID id, String tenantId) {
        AmenidadEntity entity = amenidadRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AMEN_NOT_FOUND));
        return toAmenidadDTO(entity);
    }

    @Override
    @Transactional
    public ReservaAmenidadResponseDTO solicitarReserva(ReservaAmenidadRequestDTO dto, String tenantId, UUID usuarioId) {
        return solicitarReserva(dto, tenantId, usuarioId, true);
    }

    @Override
    @Transactional
    public ReservaAmenidadResponseDTO solicitarReserva(
            ReservaAmenidadRequestDTO dto,
            String tenantId,
            UUID usuarioId,
            boolean esAdmin) {
        log.debug("Paso 1/4 - Validando horarios, amenidad, vivienda y membresía para reserva. amenidadId={}, fecha={}, esAdmin={}",
                dto.getAmenidadId(), dto.getFechaEvento(), esAdmin);

        if (dto.getHoraInicio() == null || dto.getHoraFin() == null || !dto.getHoraInicio().isBefore(dto.getHoraFin())) {
            throw new CondominioException(CondominioErrorCode.ERR_AMEN_HORARIO_INVALIDO);
        }

        if (dto.getFechaEvento() == null || dto.getFechaEvento().isBefore(LocalDate.now(ZONA_HORARIA_CONDOMINIO))) {
            throw new CondominioException(CondominioErrorCode.ERR_AMEN_HORARIO_INVALIDO,
                    "No se pueden solicitar reservaciones para fechas pasadas.");
        }

        AmenidadEntity amenidad = amenidadRepository.findByTenantIdAndId(tenantId, dto.getAmenidadId())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AMEN_NOT_FOUND));

        if (!Boolean.TRUE.equals(amenidad.getActivo())) {
            throw new CondominioException(CondominioErrorCode.ERR_AMEN_INACTIVA);
        }

        CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, dto.getCasaId())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        if (casa.getEstatus() != EstatusCasa.ACTIVA || Boolean.TRUE.equals(casa.getEsAreaComun())) {
            throw new CondominioException(CondominioErrorCode.ERR_CASA_INACTIVA,
                    "No se pueden solicitar reservaciones para unidades inactivas o áreas comunes.");
        }

        validarPertenenciaCasaSiNoAdmin(tenantId, usuarioId, casa.getId(), esAdmin,
                "solicitar reservación para casa " + casa.getId());

        log.debug("Paso 2/4 - Verificando traslape de reservación.");
        boolean overlap = reservaRepository.existsOverlapping(
                tenantId,
                amenidad.getId(),
                dto.getFechaEvento(),
                dto.getHoraInicio(),
                dto.getHoraFin(),
                ESTATUS_CANCELADOS_RECHAZADOS
        );

        if (overlap) {
            throw new CondominioException(CondominioErrorCode.ERR_AMEN_TRASLAPE);
        }

        log.debug("Paso 3/4 - Calculando importes y persistiendo reservación.");
        BigDecimal costo = amenidad.getCostoReserva() != null ? amenidad.getCostoReserva() : BigDecimal.ZERO;
        BigDecimal garantia = amenidad.getDepositoGarantia() != null ? amenidad.getDepositoGarantia() : BigDecimal.ZERO;
        BigDecimal total = costo.add(garantia);

        ReservaAmenidadEntity entity = ReservaAmenidadEntity.builder()
                .tenantId(tenantId)
                .amenidad(amenidad)
                .casa(casa)
                .usuarioSolicitanteId(usuarioId)
                .fechaEvento(dto.getFechaEvento())
                .horaInicio(dto.getHoraInicio())
                .horaFin(dto.getHoraFin())
                .motivoEvento(dto.getMotivoEvento() != null ? dto.getMotivoEvento().trim() : null)
                .costoReserva(costo)
                .depositoGarantia(garantia)
                .montoTotal(total)
                .estatus(EstatusReserva.PENDIENTE_APROBACION)
                .createdBy(usuarioId)
                .build();

        ReservaAmenidadEntity saved = reservaRepository.save(entity);
        log.info("Paso 4/4 - Solicitud de reservación registrada. id={}, tenantId={}", saved.getId(), tenantId);

        notificarNuevaReserva(saved, tenantId);
        return toReservaDTO(saved, usuarioId, esAdmin);
    }

    @Override
    @Transactional(readOnly = true)
    public ReservaAmenidadResponseDTO obtenerReservaPorId(UUID id, String tenantId) {
        return obtenerReservaPorId(id, tenantId, null, true);
    }

    @Override
    @Transactional(readOnly = true)
    public ReservaAmenidadResponseDTO obtenerReservaPorId(UUID id, String tenantId, UUID usuarioId, boolean esAdmin) {
        log.debug("Paso 1/2 - Consultando reservación por ID. id={}, tenantId={}, esAdmin={}", id, tenantId, esAdmin);
        ReservaAmenidadEntity entity = reservaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AMEN_RESERVA_NOT_FOUND));

        if (!esAdmin) {
            boolean esSolicitante = Objects.equals(entity.getUsuarioSolicitanteId(), usuarioId);
            UUID casaId = entity.getCasa() != null ? entity.getCasa().getId() : null;
            if (!esSolicitante) {
                validarPertenenciaCasaSiNoAdmin(tenantId, usuarioId, casaId, false, "consultar reservación " + id);
            }
        }

        log.debug("Paso 2/2 - Reservación recuperada exitosamente. id={}", id);
        return toReservaDTO(entity, usuarioId, esAdmin);
    }

    @Override
    @Transactional
    public ReservaAmenidadResponseDTO resolverReserva(UUID id, AprobacionReservaDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/4 - Buscando reservación para resolver. id={}, tenantId={}", id, tenantId);
        ReservaAmenidadEntity entity = reservaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AMEN_RESERVA_NOT_FOUND));

        if (entity.getEstatus() != EstatusReserva.PENDIENTE_APROBACION) {
            throw new CondominioException(CondominioErrorCode.ERR_AMEN_RESERVA_NO_CANCELABLE,
                    "La reservación ya fue resuelta o cancelada previamente (estatus actual: " + entity.getEstatus() + ").");
        }

        boolean aprobado = Boolean.TRUE.equals(dto.getAprobado());
        log.debug("Paso 2/4 - Aplicando resolución: aprobado={}", aprobado);

        if (aprobado) {
            entity.setAprobadoPorUsuarioId(usuarioId);
            entity.setFechaAprobacion(OffsetDateTime.now());

            if (entity.getMontoTotal() != null && entity.getMontoTotal().compareTo(BigDecimal.ZERO) > 0) {
                log.debug("Generando cargo automático RESERVA_AMENIDAD para casa {} por {}",
                        entity.getCasa().getNumeroIdentificador(), entity.getAmenidad().getNombre());
                CargoCasaRequestDTO cargoDto = new CargoCasaRequestDTO(
                        entity.getCasa().getId(),
                        TipoCargo.RESERVA_AMENIDAD,
                        entity.getId(),
                        "Reserva " + entity.getAmenidad().getNombre() + " (" + entity.getFechaEvento() + ")",
                        entity.getFechaEvento().getYear(),
                        entity.getFechaEvento().getMonthValue(),
                        entity.getMontoTotal(),
                        BigDecimal.ZERO,
                        LocalDate.now(ZONA_HORARIA_CONDOMINIO),
                        entity.getFechaEvento()
                );

                CargoCasaResponseDTO cargoCreado = cargoCasaService.emitirCargoIndividual(cargoDto, tenantId, usuarioId);
                entity.setCargoCasaId(cargoCreado.id());
                entity.setEstatus(cargoCreado.estatus() == EstatusCargo.PAGADO
                        ? EstatusReserva.PAGADA
                        : EstatusReserva.APROBADA);
            } else {
                entity.setEstatus(EstatusReserva.CONFIRMADA);
            }
        } else {
            String motivoRechazo = (dto.getMotivoRechazo() != null && !dto.getMotivoRechazo().isBlank())
                    ? dto.getMotivoRechazo().trim()
                    : null;
            entity.setEstatus(EstatusReserva.RECHAZADA);
            entity.setAprobadoPorUsuarioId(usuarioId);
            entity.setFechaAprobacion(OffsetDateTime.now());
            entity.setMotivoRechazoCancelacion(motivoRechazo);
        }
        entity.setUpdatedBy(usuarioId);

        log.debug("Paso 3/4 - Persistiendo resolución de reservación id={}", id);
        ReservaAmenidadEntity saved = reservaRepository.save(entity);
        log.info("Paso 4/4 - Reservación resuelta exitosamente. id={}, nuevoEstatus={}", saved.getId(), saved.getEstatus());

        notificarResolucionReserva(saved, dto, tenantId);
        return toReservaDTO(saved, usuarioId, true);
    }

    @Override
    @Transactional
    public ReservaAmenidadResponseDTO cancelarReserva(
            UUID id,
            String motivo,
            String tenantId,
            UUID usuarioId,
            boolean puedeGestionarTodo) {
        log.debug("Paso 1/4 - Validando cancelación de reservación. id={}, tenantId={}, usuarioId={}, admin={}",
                id, tenantId, usuarioId, puedeGestionarTodo);
        ReservaAmenidadEntity entity = reservaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AMEN_RESERVA_NOT_FOUND));

        if (!puedeGestionarTodo && !Objects.equals(entity.getUsuarioSolicitanteId(), usuarioId)) {
            log.warn("Bloqueo anti-IDOR en Amenidades: usuario {} intentó cancelar reserva ajena {}", usuarioId, id);
            throw new CondominioException(CondominioErrorCode.ERR_AMEN_NO_AUTORIZADO);
        }

        EstatusReserva estatusActual = entity.getEstatus();
        if (estatusActual == EstatusReserva.CANCELADA || estatusActual == EstatusReserva.RECHAZADA) {
            throw new CondominioException(CondominioErrorCode.ERR_AMEN_RESERVA_NO_CANCELABLE);
        }
        if (!puedeGestionarTodo && estatusActual != EstatusReserva.PENDIENTE_APROBACION) {
            throw new CondominioException(CondominioErrorCode.ERR_AMEN_RESERVA_NO_CANCELABLE,
                    "Solo un administrador puede cancelar una reservación ya aprobada, pagada o confirmada.");
        }

        String motivoLimpio = (motivo != null && !motivo.isBlank()) ? motivo.trim() : null;
        log.debug("Paso 2/4 - Marcando reservación como CANCELADA. id={}, estatusPrevio={}", id, estatusActual);
        entity.setEstatus(EstatusReserva.CANCELADA);
        entity.setMotivoRechazoCancelacion(motivoLimpio);
        entity.setUpdatedBy(usuarioId);

        ReservaAmenidadEntity saved = reservaRepository.save(entity);

        if (saved.getCargoCasaId() != null) {
            log.debug("Paso 3/4 - Cancelando cargo asociado cargoCasaId={}", saved.getCargoCasaId());
            String motivoCargo = motivoLimpio != null
                    ? "Cancelación de reservación: " + motivoLimpio
                    : "Cancelación de reservación de amenidad";
            cargoCasaService.cancelarCargo(saved.getCargoCasaId(), tenantId, usuarioId, motivoCargo);
        }

        log.info("Paso 4/4 - Reservación cancelada exitosamente. id={}", saved.getId());
        notificarCancelacionReserva(saved, motivoLimpio, tenantId, usuarioId);
        return toReservaDTO(saved, usuarioId, puedeGestionarTodo);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReservaAmenidadResponseDTO> listarReservasGlobal(
            String search,
            UUID amenidadId,
            UUID casaId,
            EstatusReserva estatus,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String tenantId,
            Pageable pageable) {
        log.debug("Consultando bandeja global de reservaciones. tenantId={}, amenidadId={}, casaId={}, estatus={}",
                tenantId, amenidadId, casaId, estatus);
        validarRangoFechas(fechaDesde, fechaHasta);
        Specification<ReservaAmenidadEntity> spec = construirSpecReservas(
                tenantId, amenidadId, casaId, null, null, estatus, fechaDesde, fechaHasta, search);
        return reservaRepository.findAll(spec, pageable).map(e -> toReservaDTO(e, null, true));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReservaAmenidadResponseDTO> listarReservasPorAmenidad(UUID amenidadId, String tenantId, Pageable pageable) {
        return listarReservasPorAmenidad(amenidadId, null, null, null, tenantId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReservaAmenidadResponseDTO> listarReservasPorAmenidad(
            UUID amenidadId,
            EstatusReserva estatus,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String tenantId,
            Pageable pageable) {
        validarRangoFechas(fechaDesde, fechaHasta);
        Specification<ReservaAmenidadEntity> spec = construirSpecReservas(
                tenantId, amenidadId, null, null, null, estatus, fechaDesde, fechaHasta, null);
        return reservaRepository.findAll(spec, pageable).map(this::toReservaDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReservaAmenidadResponseDTO> listarReservasPorCasa(UUID casaId, String tenantId, Pageable pageable) {
        return listarReservasPorCasa(casaId, null, null, null, null, tenantId, null, true, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReservaAmenidadResponseDTO> listarReservasPorCasa(
            UUID casaId,
            UUID amenidadId,
            EstatusReserva estatus,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String tenantId,
            UUID usuarioId,
            boolean esAdmin,
            Pageable pageable) {
        validarPertenenciaCasaSiNoAdmin(tenantId, usuarioId, casaId, esAdmin, "listar reservaciones de casa " + casaId);
        validarRangoFechas(fechaDesde, fechaHasta);
        Specification<ReservaAmenidadEntity> spec = construirSpecReservas(
                tenantId, amenidadId, casaId, null, null, estatus, fechaDesde, fechaHasta, null);
        return reservaRepository.findAll(spec, pageable).map(e -> toReservaDTO(e, usuarioId, esAdmin));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReservaAmenidadResponseDTO> listarMisReservas(String tenantId, UUID usuarioId, Pageable pageable) {
        return listarMisReservas(null, null, null, null, null, null, false, tenantId, usuarioId, false, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReservaAmenidadResponseDTO> listarMisReservas(
            UUID casaId,
            UUID amenidadId,
            EstatusReserva estatus,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String search,
            String tenantId,
            UUID usuarioId,
            Pageable pageable) {
        return listarMisReservas(casaId, amenidadId, estatus, fechaDesde, fechaHasta, search, false,
                tenantId, usuarioId, false, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReservaAmenidadResponseDTO> listarMisReservas(
            UUID casaId,
            UUID amenidadId,
            EstatusReserva estatus,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String search,
            boolean soloPropias,
            String tenantId,
            UUID usuarioId,
            boolean esAdmin,
            Pageable pageable) {
        validarRangoFechas(fechaDesde, fechaHasta);

        Collection<UUID> casaIdsFiltro;
        if (casaId != null) {
            validarPertenenciaCasaSiNoAdmin(tenantId, usuarioId, casaId, esAdmin, "listar reservaciones de casa " + casaId);
            casaIdsFiltro = List.of(casaId);
        } else {
            List<UUID> casasAprobadas = usuarioCasaRepository != null
                    ? usuarioCasaRepository.findCasaIdsAprobadasByTenantIdAndUsuarioId(tenantId, usuarioId, ESTATUS_APROBADOS)
                    : List.of();
            if (casasAprobadas == null || casasAprobadas.isEmpty()) {
                return Page.empty(pageable);
            }
            casaIdsFiltro = casasAprobadas;
        }

        UUID solicitanteFiltro = soloPropias ? usuarioId : null;
        Specification<ReservaAmenidadEntity> spec = construirSpecReservas(
                tenantId, amenidadId, null, casaIdsFiltro, solicitanteFiltro, estatus, fechaDesde, fechaHasta, search);
        return reservaRepository.findAll(spec, pageable).map(e -> toReservaDTO(e, usuarioId, esAdmin));
    }

    /**
     * Sincroniza automáticamente una reservación de amenidad al estatus PAGADA cuando su
     * CargoCasa asociado (TipoCargo.RESERVA_AMENIDAD) queda liquidado por completo.
     */
    public static void sincronizarReservaPagadaSiAplica(
            ReservaAmenidadRepository reservaRepository,
            NotificationService notificationService,
            CargoCasaEntity cargo,
            UUID usuarioId) {
        if (reservaRepository == null || cargo == null
                || cargo.getTipoCargo() != TipoCargo.RESERVA_AMENIDAD
                || cargo.getEstatus() != EstatusCargo.PAGADO
                || cargo.getIdReferencia() == null) {
            return;
        }
        reservaRepository.findByTenantIdAndId(cargo.getTenantId(), cargo.getIdReferencia())
                .ifPresent(reserva -> {
                    if (reserva.getEstatus() == EstatusReserva.APROBADA) {
                        reserva.setEstatus(EstatusReserva.PAGADA);
                        reserva.setUpdatedBy(usuarioId);
                        ReservaAmenidadEntity saved = reservaRepository.save(reserva);
                        notificarReservaPagada(notificationService, saved != null ? saved : reserva, cargo);
                    }
                });
    }

    /**
     * Sincronización bidireccional: cuando un CargoCasa de tipo RESERVA_AMENIDAD es cancelado
     * desde Finanzas, cancela automáticamente la reservación vigente y notifica al solicitante.
     */
    public static void sincronizarReservaCanceladaSiAplica(
            ReservaAmenidadRepository reservaRepository,
            NotificationService notificationService,
            CargoCasaEntity cargo,
            UUID usuarioId,
            String motivo) {
        if (reservaRepository == null || cargo == null
                || cargo.getTipoCargo() != TipoCargo.RESERVA_AMENIDAD
                || cargo.getIdReferencia() == null) {
            return;
        }
        reservaRepository.findByTenantIdAndId(cargo.getTenantId(), cargo.getIdReferencia())
                .ifPresent(reserva -> {
                    if (reserva.getEstatus() == EstatusReserva.CANCELADA
                            || reserva.getEstatus() == EstatusReserva.RECHAZADA) {
                        return;
                    }
                    String motivoLimpio = (motivo != null && !motivo.isBlank()) ? motivo.trim() : null;
                    reserva.setEstatus(EstatusReserva.CANCELADA);
                    reserva.setMotivoRechazoCancelacion(motivoLimpio);
                    reserva.setUpdatedBy(usuarioId);
                    ReservaAmenidadEntity saved = reservaRepository.save(reserva);
                    ReservaAmenidadEntity efectiva = saved != null ? saved : reserva;

                    if (efectiva.getUsuarioSolicitanteId() != null && notificationService != null) {
                        String tenantId = efectiva.getTenantId() != null ? efectiva.getTenantId() : cargo.getTenantId();
                        String amenidadNombre = obtenerNombreAmenidad(efectiva);
                        String contenidoBase = String.format(
                                "Tu reservación de %s (%s) fue cancelada al anularse el cargo asociado.",
                                amenidadNombre,
                                efectiva.getFechaEvento() != null ? efectiva.getFechaEvento() : "");
                        String contenido = motivoLimpio != null ? contenidoBase + " Motivo: " + motivoLimpio : contenidoBase;

                        Map<String, Object> metadatos = construirMetadatosReserva(
                                efectiva, cargo, CodigoEventoNotificacion.RESERVA_AMENIDAD_CANCELADA,
                                "/amenidades/mis-reservas", "Ver Mis Reservas");
                        if (motivoLimpio != null) {
                            metadatos.put("motivoCancelacion", motivoLimpio);
                        }

                        NotificationRequestDTO notif = NotificationRequestDTO.builder()
                                .titulo("Reservación cancelada - " + amenidadNombre)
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

    private void notificarNuevaReserva(ReservaAmenidadEntity reserva, String tenantId) {
        String amenidadNombre = obtenerNombreAmenidad(reserva);
        String casaNumero = obtenerNumeroCasa(reserva, null);
        String titulo = "Nueva solicitud de reservación - " + amenidadNombre;
        String contenido = String.format(
                "%s solicitó reservar %s para el %s (%s - %s). Revisa la bandeja para aprobar o rechazar.",
                casaNumero, amenidadNombre, reserva.getFechaEvento(),
                reserva.getHoraInicio(), reserva.getHoraFin());

        Map<String, Object> metadatos = construirMetadatosReserva(
                reserva, null, CodigoEventoNotificacion.RESERVA_AMENIDAD_NUEVA,
                "/amenidades/gestion?tab=reservas", "Revisar Solicitud");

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

    private void notificarResolucionReserva(
            ReservaAmenidadEntity reserva,
            AprobacionReservaDTO dto,
            String tenantId) {
        if (reserva.getUsuarioSolicitanteId() == null) {
            return;
        }

        String amenidadNombre = obtenerNombreAmenidad(reserva);
        boolean aprobada = Boolean.TRUE.equals(dto.getAprobado());

        if (aprobada) {
            boolean pendientePago = reserva.getEstatus() == EstatusReserva.APROBADA && reserva.getCargoCasaId() != null;
            String accionUrl = pendientePago
                    ? "/cuentas/mi-cuenta?cargoId=" + reserva.getCargoCasaId()
                    : "/amenidades/mis-reservas";
            String accionTexto = pendientePago ? "Ir a Pagar" : "Ver Mis Reservas";
            String titulo = "Reservación aprobada - " + amenidadNombre;
            String contenido = pendientePago
                    ? String.format(
                            "Tu reservación de %s (%s) fue aprobada. Se generó un cargo por $%s MXN pendiente de pago.",
                            amenidadNombre, reserva.getFechaEvento(), reserva.getMontoTotal())
                    : String.format(
                            "Tu reservación de %s (%s, %s - %s) fue aprobada y confirmada.",
                            amenidadNombre, reserva.getFechaEvento(), reserva.getHoraInicio(), reserva.getHoraFin());

            Map<String, Object> metadatos = construirMetadatosReserva(
                    reserva, null, CodigoEventoNotificacion.RESERVA_AMENIDAD_APROBADA,
                    accionUrl, accionTexto);

            NotificationRequestDTO notif = NotificationRequestDTO.builder()
                    .titulo(titulo)
                    .contenido(contenido)
                    .tipo(TipoNotificacion.SUCCESS.name())
                    .canal("WEBSOCKET")
                    .usuarioDestinoId(reserva.getUsuarioSolicitanteId().toString())
                    .rolDestino(null)
                    .esBroadcast(false)
                    .metadatos(metadatos)
                    .build();

            enviarNotificacionSegura(notificationService, tenantId, notif);
        } else {
            String motivoRechazo = reserva.getMotivoRechazoCancelacion();
            String titulo = "Reservación rechazada - " + amenidadNombre;
            String contenido = String.format(
                    "Tu solicitud de reservación de %s (%s) no fue aprobada. Motivo: %s",
                    amenidadNombre, reserva.getFechaEvento(),
                    motivoRechazo != null ? motivoRechazo : "No especificado");

            Map<String, Object> metadatos = construirMetadatosReserva(
                    reserva, null, CodigoEventoNotificacion.RESERVA_AMENIDAD_RECHAZADA,
                    "/amenidades/mis-reservas", "Ver Mis Reservas");
            if (motivoRechazo != null) {
                metadatos.put("motivoRechazo", motivoRechazo);
            }

            NotificationRequestDTO notif = NotificationRequestDTO.builder()
                    .titulo(titulo)
                    .contenido(contenido)
                    .tipo(TipoNotificacion.ERROR.name())
                    .canal("WEBSOCKET")
                    .usuarioDestinoId(reserva.getUsuarioSolicitanteId().toString())
                    .rolDestino(null)
                    .esBroadcast(false)
                    .metadatos(metadatos)
                    .build();

            enviarNotificacionSegura(notificationService, tenantId, notif);
        }
    }

    private void notificarCancelacionReserva(
            ReservaAmenidadEntity reserva,
            String motivoLimpio,
            String tenantId,
            UUID usuarioEjecutorId) {
        boolean canceladaPorSolicitante = reserva.getUsuarioSolicitanteId() != null
                && reserva.getUsuarioSolicitanteId().equals(usuarioEjecutorId);

        if (!canceladaPorSolicitante && reserva.getUsuarioSolicitanteId() == null) {
            return;
        }

        String amenidadNombre = obtenerNombreAmenidad(reserva);
        String casaNumero = obtenerNumeroCasa(reserva, null);

        String accionUrl = canceladaPorSolicitante ? "/amenidades/gestion?tab=reservas" : "/amenidades/mis-reservas";
        String accionTexto = canceladaPorSolicitante ? "Ver Reservaciones" : "Ver Mis Reservas";
        String destinatarioId = canceladaPorSolicitante ? null : reserva.getUsuarioSolicitanteId().toString();
        String rolDestino = canceladaPorSolicitante ? "ADMIN" : null;

        String titulo = "Reservación cancelada - " + amenidadNombre;
        String baseContenido = canceladaPorSolicitante
                ? String.format("%s canceló su reservación de %s (%s).", casaNumero, amenidadNombre, reserva.getFechaEvento())
                : String.format("La administración canceló tu reservación de %s (%s).", amenidadNombre, reserva.getFechaEvento());
        String contenido = motivoLimpio != null ? baseContenido + " Motivo: " + motivoLimpio : baseContenido;

        Map<String, Object> metadatos = construirMetadatosReserva(
                reserva, null, CodigoEventoNotificacion.RESERVA_AMENIDAD_CANCELADA,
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

    private static void notificarReservaPagada(
            NotificationService notificationService,
            ReservaAmenidadEntity reserva,
            CargoCasaEntity cargo) {
        if (notificationService == null || reserva == null || cargo == null) {
            return;
        }
        String tenantId = reserva.getTenantId() != null ? reserva.getTenantId() : cargo.getTenantId();
        String amenidadNombre = obtenerNombreAmenidad(reserva);
        String casaNumero = obtenerNumeroCasa(reserva, cargo);
        BigDecimal montoTotal = reserva.getMontoTotal() != null ? reserva.getMontoTotal() : BigDecimal.ZERO;

        Map<String, Object> metaAdmin = construirMetadatosReserva(
                reserva, cargo, CodigoEventoNotificacion.RESERVA_AMENIDAD_PAGADA,
                "/amenidades/gestion?tab=reservas", "Ver Reservaciones");
        NotificationRequestDTO notifAdmin = NotificationRequestDTO.builder()
                .titulo("Reservación pagada - " + amenidadNombre)
                .contenido(String.format(
                        "%s liquidó el cargo de la reservación de %s (%s) por $%s MXN.",
                        casaNumero, amenidadNombre, reserva.getFechaEvento(), montoTotal))
                .tipo(TipoNotificacion.PAYMENT.name())
                .canal("WEBSOCKET")
                .usuarioDestinoId(null)
                .rolDestino("ADMIN")
                .esBroadcast(false)
                .metadatos(metaAdmin)
                .build();
        enviarNotificacionSegura(notificationService, tenantId, notifAdmin);

        if (reserva.getUsuarioSolicitanteId() != null) {
            Map<String, Object> metaResidente = construirMetadatosReserva(
                    reserva, cargo, CodigoEventoNotificacion.RESERVA_AMENIDAD_PAGADA,
                    "/amenidades/mis-reservas", "Ver Mis Reservas");
            NotificationRequestDTO notifResidente = NotificationRequestDTO.builder()
                    .titulo("Pago acreditado para tu reservación - " + amenidadNombre)
                    .contenido(String.format(
                            "El pago de tu reservación de %s (%s) por $%s MXN fue acreditado exitosamente.",
                            amenidadNombre, reserva.getFechaEvento(), montoTotal))
                    .tipo(TipoNotificacion.PAYMENT.name())
                    .canal("WEBSOCKET")
                    .usuarioDestinoId(reserva.getUsuarioSolicitanteId().toString())
                    .rolDestino(null)
                    .esBroadcast(false)
                    .metadatos(metaResidente)
                    .build();
            enviarNotificacionSegura(notificationService, tenantId, notifResidente);
        }
    }

    private static Map<String, Object> construirMetadatosReserva(
            ReservaAmenidadEntity reserva,
            CargoCasaEntity cargo,
            CodigoEventoNotificacion codigoEvento,
            String accionUrl,
            String accionTexto) {
        Map<String, Object> metadatos = new HashMap<>();
        CasaEntity casaRef = reserva.getCasa() != null ? reserva.getCasa() : (cargo != null ? cargo.getCasa() : null);

        metadatos.put("codigoEvento", codigoEvento.name());
        metadatos.put("reservaId", reserva.getId() != null ? reserva.getId().toString() : "");
        metadatos.put("amenidadId", reserva.getAmenidad() != null && reserva.getAmenidad().getId() != null
                ? reserva.getAmenidad().getId().toString() : "");
        metadatos.put("nombreAmenidad", obtenerNombreAmenidad(reserva));
        metadatos.put("casaId", casaRef != null && casaRef.getId() != null ? casaRef.getId().toString() : "");
        metadatos.put("casaNumero", obtenerNumeroCasa(reserva, cargo));
        metadatos.put("fechaEvento", reserva.getFechaEvento() != null ? reserva.getFechaEvento().toString() : "");
        metadatos.put("horaInicio", reserva.getHoraInicio() != null ? reserva.getHoraInicio().toString() : "");
        metadatos.put("horaFin", reserva.getHoraFin() != null ? reserva.getHoraFin().toString() : "");
        metadatos.put("montoTotal", reserva.getMontoTotal() != null ? reserva.getMontoTotal() : BigDecimal.ZERO);
        metadatos.put("estatus", reserva.getEstatus() != null ? reserva.getEstatus().name() : "");

        UUID cargoCasaId = reserva.getCargoCasaId() != null
                ? reserva.getCargoCasaId()
                : (cargo != null ? cargo.getId() : null);
        if (cargoCasaId != null) {
            metadatos.put("cargoCasaId", cargoCasaId.toString());
        }

        metadatos.put("accionUrl", accionUrl);
        metadatos.put("accionTexto", accionTexto);
        metadatos.put("accionTipo", "NAVIGATE");
        return metadatos;
    }

    private static String obtenerNombreAmenidad(ReservaAmenidadEntity reserva) {
        return (reserva != null && reserva.getAmenidad() != null && reserva.getAmenidad().getNombre() != null)
                ? reserva.getAmenidad().getNombre()
                : "Amenidad";
    }

    private static String obtenerNumeroCasa(ReservaAmenidadEntity reserva, CargoCasaEntity cargo) {
        CasaEntity casaRef = reserva != null && reserva.getCasa() != null
                ? reserva.getCasa()
                : (cargo != null ? cargo.getCasa() : null);
        return (casaRef != null && casaRef.getNumeroIdentificador() != null && !casaRef.getNumeroIdentificador().isBlank())
                ? casaRef.getNumeroIdentificador()
                : "Vivienda";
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
            log.warn("No se pudo despachar notificación de reservación en tenant={}: {}", tenantId, e.getMessage());
        }
    }

    private Specification<ReservaAmenidadEntity> construirSpecReservas(
            String tenantId,
            UUID amenidadId,
            UUID casaId,
            Collection<UUID> casaIds,
            UUID usuarioSolicitanteId,
            EstatusReserva estatus,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String search) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));

            if (amenidadId != null) {
                predicates.add(cb.equal(root.get("amenidad").get("id"), amenidadId));
            }
            if (casaId != null) {
                predicates.add(cb.equal(root.get("casa").get("id"), casaId));
            } else if (casaIds != null && !casaIds.isEmpty()) {
                predicates.add(root.get("casa").get("id").in(casaIds));
            }
            if (usuarioSolicitanteId != null) {
                predicates.add(cb.equal(root.get("usuarioSolicitanteId"), usuarioSolicitanteId));
            }
            if (estatus != null) {
                predicates.add(cb.equal(root.get("estatus"), estatus));
            }
            if (fechaDesde != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("fechaEvento"), fechaDesde));
            }
            if (fechaHasta != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("fechaEvento"), fechaHasta));
            }
            if (search != null && !search.isBlank()) {
                String patron = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("amenidad").get("nombre")), patron),
                        cb.like(cb.lower(root.get("casa").get("numeroIdentificador")), patron),
                        cb.like(cb.lower(cb.coalesce(root.get("motivoEvento"), "")), patron)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private void validarRangoFechas(LocalDate fechaDesde, LocalDate fechaHasta) {
        if (fechaDesde != null && fechaHasta != null && fechaDesde.isAfter(fechaHasta)) {
            throw new CondominioException(CondominioErrorCode.ERR_CASA_DATOS_INVALIDOS,
                    "La fechaDesde no puede ser posterior a fechaHasta.");
        }
    }

    private void validarPertenenciaCasaSiNoAdmin(
            String tenantId,
            UUID usuarioId,
            UUID casaId,
            boolean esAdmin,
            String accion) {
        if (esAdmin) {
            return;
        }
        if (usuarioId == null || casaId == null || usuarioCasaRepository == null) {
            throw new CondominioException(CondominioErrorCode.ERR_AMEN_NO_AUTORIZADO);
        }
        boolean autorizado = usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                tenantId, usuarioId, casaId, ESTATUS_APROBADOS);
        if (!autorizado) {
            log.warn("Bloqueo anti-IDOR/BOLA en Amenidades: usuarioId={} intentó {} en casaId={}, tenant={}",
                    usuarioId, accion, casaId, tenantId);
            throw new CondominioException(CondominioErrorCode.ERR_AMEN_NO_AUTORIZADO);
        }
    }

    private AmenidadDTO toAmenidadDTO(AmenidadEntity entity) {
        return AmenidadDTO.builder()
                .id(entity.getId())
                .nombre(entity.getNombre())
                .descripcion(entity.getDescripcion())
                .costoReserva(entity.getCostoReserva())
                .depositoGarantia(entity.getDepositoGarantia())
                .capacidadMaximaPersonas(entity.getCapacidadMaximaPersonas())
                .reglamentoPdfUrl(entity.getReglamentoPdfUrl())
                .activo(entity.getActivo())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private ReservaAmenidadResponseDTO toReservaDTO(ReservaAmenidadEntity entity) {
        return ReservaAmenidadResponseDTO.fromEntity(entity);
    }

    private ReservaAmenidadResponseDTO toReservaDTO(ReservaAmenidadEntity entity, UUID usuarioActualId, boolean esAdmin) {
        return ReservaAmenidadResponseDTO.fromEntity(entity, usuarioActualId, esAdmin);
    }
}
