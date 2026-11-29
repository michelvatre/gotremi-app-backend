package com.gotremi.modules.condominio.service.impl;

import com.gotremi.modules.condominio.dto.AmenidadDTO;
import com.gotremi.modules.condominio.dto.AprobacionReservaDTO;
import com.gotremi.modules.condominio.dto.CargoCasaRequestDTO;
import com.gotremi.modules.condominio.dto.CargoCasaResponseDTO;
import com.gotremi.modules.condominio.dto.ReservaAmenidadRequestDTO;
import com.gotremi.modules.condominio.dto.ReservaAmenidadResponseDTO;
import com.gotremi.modules.condominio.entity.AmenidadEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.ReservaAmenidadEntity;
import com.gotremi.modules.condominio.enums.EstatusReserva;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.AmenidadRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.ReservaAmenidadRepository;
import com.gotremi.modules.condominio.service.AmenidadService;
import com.gotremi.modules.condominio.service.CargoCasaService;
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
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AmenidadServiceImpl implements AmenidadService {

    private final AmenidadRepository amenidadRepository;
    private final ReservaAmenidadRepository reservaRepository;
    private final CasaRepository casaRepository;
    private final CargoCasaService cargoCasaService;

    private static final Set<EstatusReserva> ESTATUS_CANCELADOS_RECHAZADOS = Set.of(
            EstatusReserva.CANCELADA,
            EstatusReserva.RECHAZADA
    );

    @Override
    @Transactional
    public AmenidadDTO crearAmenidad(AmenidadDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/2 - Creando nueva amenidad. tenantId={}, nombre={}", tenantId, dto.getNombre());

        AmenidadEntity entity = AmenidadEntity.builder()
                .tenantId(tenantId)
                .nombre(dto.getNombre().trim())
                .descripcion(dto.getDescripcion())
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

        log.debug("Paso 2/3 - Aplicando cambios a amenidad {}", entity.getNombre());
        entity.setNombre(dto.getNombre().trim());
        entity.setDescripcion(dto.getDescripcion());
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
        log.debug("Paso 1/2 - Buscando amenidad para baja. id={}, tenantId={}", id, tenantId);
        AmenidadEntity entity = amenidadRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AMEN_NOT_FOUND));

        entity.setActivo(false);
        entity.setUpdatedBy(usuarioId);
        amenidadRepository.save(entity);
        log.info("Paso 2/2 - Amenidad desactivada/eliminada lógicamente. id={}, tenantId={}", id, tenantId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AmenidadDTO> listarAmenidadesActivas(String tenantId) {
        return amenidadRepository.findByTenantIdAndActivoTrue(tenantId).stream()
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
        log.debug("Paso 1/4 - Validando horarios y amenidad para reserva. amenidadId={}, fecha={}", dto.getAmenidadId(), dto.getFechaEvento());

        if (dto.getHoraInicio() == null || dto.getHoraFin() == null || !dto.getHoraInicio().isBefore(dto.getHoraFin())) {
            throw new CondominioException(CondominioErrorCode.ERR_AMEN_HORARIO_INVALIDO);
        }

        AmenidadEntity amenidad = amenidadRepository.findByTenantIdAndId(tenantId, dto.getAmenidadId())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AMEN_NOT_FOUND));

        if (!Boolean.TRUE.equals(amenidad.getActivo())) {
            throw new CondominioException(CondominioErrorCode.ERR_AMEN_INACTIVA);
        }

        CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, dto.getCasaId())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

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
                .motivoEvento(dto.getMotivoEvento())
                .costoReserva(costo)
                .depositoGarantia(garantia)
                .montoTotal(total)
                .estatus(EstatusReserva.PENDIENTE_APROBACION)
                .createdBy(usuarioId)
                .build();

        ReservaAmenidadEntity saved = reservaRepository.save(entity);
        log.info("Paso 4/4 - Solicitud de reservación registrada. id={}, tenantId={}", saved.getId(), tenantId);

        return toReservaDTO(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ReservaAmenidadResponseDTO obtenerReservaPorId(UUID id, String tenantId) {
        log.debug("Consultando reservación por ID. id={}, tenantId={}", id, tenantId);
        ReservaAmenidadEntity entity = reservaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AMEN_RESERVA_NOT_FOUND));
        return toReservaDTO(entity);
    }

    @Override
    @Transactional
    public ReservaAmenidadResponseDTO resolverReserva(UUID id, AprobacionReservaDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/3 - Buscando reservación para resolver. id={}, tenantId={}", id, tenantId);
        ReservaAmenidadEntity entity = reservaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AMEN_RESERVA_NOT_FOUND));

        if (entity.getEstatus() != EstatusReserva.PENDIENTE_APROBACION) {
            throw new CondominioException(CondominioErrorCode.ERR_AMEN_RESERVA_NO_CANCELABLE);
        }

        boolean aprobado = Boolean.TRUE.equals(dto.getAprobado());
        log.debug("Paso 2/3 - Aplicando resolución: aprobado={}", aprobado);

        if (aprobado) {
            entity.setEstatus(EstatusReserva.APROBADA);
            entity.setAprobadoPorUsuarioId(usuarioId);
            entity.setFechaAprobacion(OffsetDateTime.now());

            // Si tiene costo asociado, generar el cargo correspondiente a la casa
            if (entity.getMontoTotal() != null && entity.getMontoTotal().compareTo(BigDecimal.ZERO) > 0) {
                log.debug("Generando cargo para casa {} por concepto de reservación de {}", entity.getCasa().getNumeroIdentificador(), entity.getAmenidad().getNombre());
                CargoCasaRequestDTO cargoDto = new CargoCasaRequestDTO(
                        entity.getCasa().getId(),
                        TipoCargo.RESERVA_AMENIDAD,
                        entity.getId(),
                        "Reserva " + entity.getAmenidad().getNombre() + " (" + entity.getFechaEvento() + ")",
                        entity.getFechaEvento().getYear(),
                        entity.getFechaEvento().getMonthValue(),
                        entity.getMontoTotal(),
                        BigDecimal.ZERO,
                        LocalDate.now(),
                        entity.getFechaEvento()
                );

                CargoCasaResponseDTO cargoCreado = cargoCasaService.emitirCargoIndividual(cargoDto, tenantId, usuarioId);
                entity.setCargoCasaId(cargoCreado.id());
            }
        } else {
            entity.setEstatus(EstatusReserva.RECHAZADA);
            entity.setAprobadoPorUsuarioId(usuarioId);
            entity.setFechaAprobacion(OffsetDateTime.now());
        }
        entity.setUpdatedBy(usuarioId);

        ReservaAmenidadEntity saved = reservaRepository.save(entity);
        log.info("Paso 3/3 - Reservación resuelta exitosamente. id={}, nuevoEstatus={}", saved.getId(), saved.getEstatus());

        return toReservaDTO(saved);
    }

    @Override
    @Transactional
    public ReservaAmenidadResponseDTO cancelarReserva(UUID id, String motivo, String tenantId, UUID usuarioId, boolean puedeGestionarTodo) {
        log.debug("Paso 1/3 - Buscando reservación para cancelar. id={}, tenantId={}, usuarioId={}", id, tenantId, usuarioId);
        ReservaAmenidadEntity entity = reservaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_AMEN_RESERVA_NOT_FOUND));

        if (!puedeGestionarTodo && !Objects.equals(entity.getUsuarioSolicitanteId(), usuarioId)) {
            log.warn("Usuario {} no autorizado para cancelar reserva ajena {}", usuarioId, id);
            throw new CondominioException(CondominioErrorCode.ERR_AMEN_NO_AUTORIZADO);
        }

        if (entity.getEstatus() == EstatusReserva.CANCELADA || entity.getEstatus() == EstatusReserva.RECHAZADA) {
            throw new CondominioException(CondominioErrorCode.ERR_AMEN_RESERVA_NO_CANCELABLE);
        }

        log.debug("Paso 2/3 - Cancelando reservación y anulando cargo asociado si aplica.");
        entity.setEstatus(EstatusReserva.CANCELADA);
        entity.setUpdatedBy(usuarioId);

        if (entity.getCargoCasaId() != null) {
            try {
                cargoCasaService.cancelarCargo(entity.getCargoCasaId(), tenantId, usuarioId, "Cancelación de reservación");
            } catch (Exception e) {
                log.warn("No se pudo cancelar el cargo asociado a la reserva {}: {}", id, e.getMessage());
            }
        }

        ReservaAmenidadEntity saved = reservaRepository.save(entity);
        log.info("Paso 3/3 - Reservación cancelada exitosamente. id={}", saved.getId());

        return toReservaDTO(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReservaAmenidadResponseDTO> listarReservasPorAmenidad(UUID amenidadId, String tenantId, Pageable pageable) {
        return reservaRepository.findByTenantIdAndAmenidadId(tenantId, amenidadId, pageable).map(this::toReservaDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReservaAmenidadResponseDTO> listarReservasPorCasa(UUID casaId, String tenantId, Pageable pageable) {
        return reservaRepository.findByTenantIdAndCasaId(tenantId, casaId, pageable).map(this::toReservaDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReservaAmenidadResponseDTO> listarMisReservas(String tenantId, UUID usuarioId, Pageable pageable) {
        return reservaRepository.findByTenantIdAndUsuarioSolicitanteId(tenantId, usuarioId, pageable).map(this::toReservaDTO);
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
        return ReservaAmenidadResponseDTO.builder()
                .id(entity.getId())
                .amenidadId(entity.getAmenidad() != null ? entity.getAmenidad().getId() : null)
                .nombreAmenidad(entity.getAmenidad() != null ? entity.getAmenidad().getNombre() : null)
                .casaId(entity.getCasa() != null ? entity.getCasa().getId() : null)
                .numeroCasa(entity.getCasa() != null ? entity.getCasa().getNumeroIdentificador() : null)
                .usuarioSolicitanteId(entity.getUsuarioSolicitanteId())
                .fechaEvento(entity.getFechaEvento())
                .horaInicio(entity.getHoraInicio())
                .horaFin(entity.getHoraFin())
                .motivoEvento(entity.getMotivoEvento())
                .costoReserva(entity.getCostoReserva())
                .depositoGarantia(entity.getDepositoGarantia())
                .montoTotal(entity.getMontoTotal())
                .cargoCasaId(entity.getCargoCasaId())
                .estatus(entity.getEstatus())
                .aprobadoPorUsuarioId(entity.getAprobadoPorUsuarioId())
                .fechaAprobacion(entity.getFechaAprobacion())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
