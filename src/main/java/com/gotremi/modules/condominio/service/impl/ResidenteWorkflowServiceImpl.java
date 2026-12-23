package com.gotremi.modules.condominio.service.impl;

import com.gotremi.core.client.dto.M2mRoleSyncResponseDTO;
import com.gotremi.core.client.dto.UserSummaryDTO;
import com.gotremi.core.notification.dto.NotificationRequestDTO;
import com.gotremi.core.notification.dto.TipoNotificacion;
import com.gotremi.core.notification.service.NotificationService;
import com.gotremi.core.storage.dto.FileDownloadDTO;
import com.gotremi.core.storage.exception.FileErrorCode;
import com.gotremi.core.storage.exception.FileStorageException;
import com.gotremi.core.storage.service.FileStorageService;
import com.gotremi.modules.condominio.dto.AprobacionResidenteRequestDTO;
import com.gotremi.modules.condominio.dto.SolicitudResidenteRequestDTO;
import com.gotremi.modules.condominio.dto.UsuarioCasaActualizacionRequestDTO;
import com.gotremi.modules.condominio.dto.UsuarioCasaResponseDTO;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.UsuarioCasaEntity;
import com.gotremi.modules.condominio.enums.CodigoEventoNotificacion;
import com.gotremi.modules.condominio.enums.EstatusAprobacion;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.TipoRelacionUsuario;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.UsuarioCasaRepository;
import com.gotremi.modules.condominio.service.ResidenteWorkflowService;
import com.gotremi.modules.condominio.service.RoleSyncService;
import com.gotremi.modules.condominio.service.UserDirectoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.core.TypedPropertyPath;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResidenteWorkflowServiceImpl implements ResidenteWorkflowService {

    private static final ZoneId ZONA_HORARIA_CONDOMINIO = ZoneId.of("America/Mexico_City");
    private static final int MAX_HYBRID_SEARCH_BATCH = 1000;

    private final UsuarioCasaRepository usuarioCasaRepository;
    private final CasaRepository casaRepository;
    private final CargoCasaRepository cargoCasaRepository;
    private final NotificationService notificationService;
    private final UserDirectoryService userDirectoryService;
    private final FileStorageService fileStorageService;
    private final RoleSyncService roleSyncService;

    private static final List<EstatusCargo> ESTATUS_CARGOS_PENDIENTES = List.of(
            EstatusCargo.PENDIENTE,
            EstatusCargo.PAGADO_PARCIAL,
            EstatusCargo.VENCIDO
    );

    private static final Set<EstatusAprobacion> ESTATUS_ACTIVOS_O_PENDIENTES = Set.of(
            EstatusAprobacion.PENDIENTE,
            EstatusAprobacion.APROBADO_DUENO,
            EstatusAprobacion.APROBADO_ADMIN
    );

    private static final Set<EstatusAprobacion> ESTATUS_APROBADOS = Set.of(
            EstatusAprobacion.APROBADO_DUENO,
            EstatusAprobacion.APROBADO_ADMIN
    );

    private static final Set<EstatusAprobacion> ESTATUS_RECHAZADOS_O_REVOCADOS = Set.of(
            EstatusAprobacion.RECHAZADO,
            EstatusAprobacion.REVOCADO
    );

    @Override
    @Transactional
    public UsuarioCasaResponseDTO solicitarVinculacion(SolicitudResidenteRequestDTO requestDTO, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/5 - Validando existencia y estatus de casa. casaId={}, tenantId={}, usuarioId={}",
                requestDTO.casaId(), tenantId, usuarioId);

        CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, requestDTO.casaId())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        if (casa.getEstatus() != EstatusCasa.ACTIVA) {
            log.warn("Fallo de negocio: La casa '{}' se encuentra en estatus '{}'",
                    casa.getNumeroIdentificador(), casa.getEstatus());
            throw new CondominioException(CondominioErrorCode.ERR_CASA_INACTIVA);
        }

        if (Boolean.TRUE.equals(casa.getEsAreaComun())) {
            log.warn("Fallo de negocio: Intento de vinculación residencial a área común '{}'",
                    casa.getNumeroIdentificador());
            throw new CondominioException(CondominioErrorCode.ERR_CASA_INACTIVA,
                    "No es posible solicitar vinculación residencial a una unidad de área común del condominio.");
        }

        log.debug("Paso 2/5 - Verificando historial de solicitudes o vinculaciones para esta casa.");
        Optional<UsuarioCasaEntity> registroExistente = usuarioCasaRepository.findByTenantIdAndUsuarioIdAndCasaId(
                tenantId, usuarioId, casa.getId());

        if (registroExistente.isPresent() && ESTATUS_ACTIVOS_O_PENDIENTES.contains(registroExistente.get().getEstatusAprobacion())) {
            log.warn("Fallo de negocio: El usuario {} ya tiene una vinculación activa o pendiente ({}) para la casa {}",
                    usuarioId, registroExistente.get().getEstatusAprobacion(), casa.getId());
            throw new CondominioException(CondominioErrorCode.ERR_VINC_SOLICITUD_DUPLICADA);
        }

        boolean solicitaPropietarioPrincipal = Boolean.TRUE.equals(requestDTO.esPropietarioPrincipal());
        Optional<UsuarioCasaEntity> propietarioActual = usuarioCasaRepository.findPropietarioPrincipalActivo(
                tenantId, casa.getId(), ESTATUS_APROBADOS);

        if (solicitaPropietarioPrincipal && propietarioActual.isPresent()) {
            log.debug("La casa ya cuenta con un propietario principal ({}), se registrará como copropietario.",
                    propietarioActual.get().getUsuarioId());
            solicitaPropietarioPrincipal = false;
        }

        boolean tieneFavorita = usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndEsFavoritaTrue(tenantId, usuarioId);
        boolean marcarFavorita = !tieneFavorita;

        log.debug("Paso 3/5 - Construyendo o actualizando y persistiendo registro de vinculación.");
        UsuarioCasaEntity vinculacion;
        if (registroExistente.isPresent()) {
            OffsetDateTime ahora = OffsetDateTime.now();
            vinculacion = registroExistente.get();
            String docAnterior = vinculacion.getDocumentoAcreditacionUrl();
            String docNuevo = requestDTO.documentoAcreditacionUrl() != null ? requestDTO.documentoAcreditacionUrl().trim() : null;
            if (docAnterior != null && !docAnterior.isBlank() && !docAnterior.equals(docNuevo)) {
                purgarDocumentoAcreditacionStorage(docAnterior, tenantId, usuarioId);
            }
            vinculacion.setTipoRelacion(requestDTO.tipoRelacion());
            vinculacion.setEsPropietarioPrincipal(solicitaPropietarioPrincipal);
            vinculacion.setEsFavorita(marcarFavorita || Boolean.TRUE.equals(vinculacion.getEsFavorita()));
            vinculacion.setEstatusAprobacion(EstatusAprobacion.PENDIENTE);
            vinculacion.setDocumentoAcreditacionUrl(docNuevo);
            vinculacion.setAprobadoPorUsuarioId(null);
            vinculacion.setFechaAprobacion(null);
            vinculacion.setMotivoRechazo(null);
            vinculacion.setCreatedAt(ahora);
            vinculacion.setUpdatedAt(ahora);
            vinculacion.setUpdatedBy(usuarioId);
        } else {
            vinculacion = UsuarioCasaEntity.builder()
                    .tenantId(tenantId)
                    .usuarioId(usuarioId)
                    .casa(casa)
                    .tipoRelacion(requestDTO.tipoRelacion())
                    .esPropietarioPrincipal(solicitaPropietarioPrincipal)
                    .esFavorita(marcarFavorita)
                    .estatusAprobacion(EstatusAprobacion.PENDIENTE)
                    .documentoAcreditacionUrl(requestDTO.documentoAcreditacionUrl())
                    .createdBy(usuarioId)
                    .updatedBy(usuarioId)
                    .build();
        }

        UsuarioCasaEntity saved = usuarioCasaRepository.save(vinculacion);
        log.info("Paso 4/5 - Solicitud de vinculación registrada. id={}, usuarioId={}, casaId={}",
                saved.getId(), usuarioId, casa.getId());

        try {
            notificationService.marcarLeidasNotificacionesObsoletasDeCasa(tenantId, usuarioId.toString(), casa.getId());
        } catch (Exception e) {
            log.warn("No se pudieron limpiar notificaciones previas obsoletas de la casa {}: {}", casa.getId(), e.getMessage());
        }

        notificarNuevaSolicitud(saved, propietarioActual.orElse(null), tenantId);

        return enriquecerDetalle(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public UsuarioCasaResponseDTO obtenerSolicitudPorId(UUID solicitudId, String tenantId) {
        log.debug("Paso 1/2 - Consultando detalle de solicitud/vinculación. id={}, tenantId={}", solicitudId, tenantId);

        UsuarioCasaEntity vinculacion = usuarioCasaRepository.findByTenantIdAndId(tenantId, solicitudId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_VINC_NOT_FOUND));

        log.info("Paso 2/2 - Detalle obtenido exitosamente. id={}", solicitudId);
        return enriquecerDetalle(vinculacion);
    }

    @Override
    @Transactional
    public UsuarioCasaResponseDTO resolverSolicitud(UUID solicitudId, AprobacionResidenteRequestDTO requestDTO,
                                                   String tenantId, UUID usuarioAprobador, boolean esAdmin) {
        log.debug("Paso 1/4 - Localizando solicitud de vinculación. solicitudId={}, tenantId={}, usuarioAprobador={}, esAdmin={}",
                solicitudId, tenantId, usuarioAprobador, esAdmin);

        UsuarioCasaEntity vinculacion = usuarioCasaRepository.findByTenantIdAndId(tenantId, solicitudId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_VINC_NOT_FOUND));

        if (vinculacion.getEstatusAprobacion() != EstatusAprobacion.PENDIENTE) {
            log.warn("Fallo de negocio: La solicitud {} ya se encuentra en estatus {}",
                    solicitudId, vinculacion.getEstatusAprobacion());
            throw new CondominioException(CondominioErrorCode.ERR_VINC_YA_RESUELTA);
        }

        log.debug("Paso 2/4 - Validando autorización para resolver solicitud.");
        if (!esAdmin) {
            Optional<UsuarioCasaEntity> duenoPrincipal = usuarioCasaRepository.findPropietarioPrincipalActivo(
                    tenantId, vinculacion.getCasa().getId(), ESTATUS_APROBADOS);
            if (duenoPrincipal.isEmpty() || !duenoPrincipal.get().getUsuarioId().equals(usuarioAprobador)) {
                log.warn("Autorización denegada: El usuario {} no es dueño principal ni administrador de la casa {}",
                        usuarioAprobador, vinculacion.getCasa().getId());
                throw new CondominioException(CondominioErrorCode.ERR_VINC_NO_AUTORIZADO_APROBAR);
            }
        }

        OffsetDateTime now = OffsetDateTime.now();
        log.debug("Paso 3/4 - Aplicando resolución: aprobado={}", requestDTO.aprobado());
        if (Boolean.TRUE.equals(requestDTO.aprobado())) {
            vinculacion.setEstatusAprobacion(esAdmin ? EstatusAprobacion.APROBADO_ADMIN : EstatusAprobacion.APROBADO_DUENO);
            vinculacion.setAprobadoPorUsuarioId(usuarioAprobador);
            vinculacion.setFechaAprobacion(now);
            vinculacion.setMotivoRechazo(null);
        } else {
            purgarDocumentoAcreditacionStorage(vinculacion.getDocumentoAcreditacionUrl(), tenantId, usuarioAprobador);
            vinculacion.setDocumentoAcreditacionUrl(null);
            vinculacion.setEstatusAprobacion(EstatusAprobacion.RECHAZADO);
            vinculacion.setMotivoRechazo(requestDTO.motivoRechazo() != null ? requestDTO.motivoRechazo().trim() : "Solicitud denegada.");
            vinculacion.setFechaAprobacion(now);
            vinculacion.setAprobadoPorUsuarioId(usuarioAprobador);
            vinculacion.setEsFavorita(false);
        }
        vinculacion.setUpdatedBy(usuarioAprobador);

        UsuarioCasaEntity saved = usuarioCasaRepository.save(vinculacion);
        log.info("Paso 4/4 - Solicitud resuelta exitosamente. id={}, nuevoEstatus={}", saved.getId(), saved.getEstatusAprobacion());

        M2mRoleSyncResponseDTO syncResult = null;
        if (Boolean.TRUE.equals(requestDTO.aprobado())
                && saved.getTipoRelacion() == TipoRelacionUsuario.PROPIETARIO
                && roleSyncService != null) {
            syncResult = roleSyncService.sincronizarPromocionPropietario(
                    tenantId,
                    saved.getUsuarioId(),
                    "VINCULACION_PROPIETARIO_APROBADA"
            );
        }

        notificarResolucionSolicitud(saved, tenantId, syncResult);

        return enriquecerDetalle(saved);
    }

    @Override
    @Transactional
    public UsuarioCasaResponseDTO cancelarSolicitud(UUID solicitudId, String tenantId, UUID usuarioId, boolean esAdmin) {
        log.debug("Paso 1/4 - Cancelando solicitud de vinculación. id={}, tenantId={}, usuarioId={}", solicitudId, tenantId, usuarioId);

        UsuarioCasaEntity vinculacion = usuarioCasaRepository.findByTenantIdAndId(tenantId, solicitudId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_VINC_NOT_FOUND));

        if (!esAdmin && !vinculacion.getUsuarioId().equals(usuarioId)) {
            log.warn("Usuario {} no autorizado para cancelar la solicitud {}", usuarioId, solicitudId);
            throw new CondominioException(CondominioErrorCode.ERR_VINC_NO_AUTORIZADO_CANCELAR);
        }

        if (vinculacion.getEstatusAprobacion() != EstatusAprobacion.PENDIENTE) {
            log.warn("La solicitud {} ya no se encuentra pendiente para cancelación", solicitudId);
            throw new CondominioException(CondominioErrorCode.ERR_VINC_SOLICITUD_NO_CANCELABLE);
        }

        log.debug("Paso 2/4 - Localizando dueño principal si existe para notificación.");
        Optional<UsuarioCasaEntity> duenoPrincipal = usuarioCasaRepository.findPropietarioPrincipalActivo(
                tenantId, vinculacion.getCasa().getId(), ESTATUS_APROBADOS);

        purgarDocumentoAcreditacionStorage(vinculacion.getDocumentoAcreditacionUrl(), tenantId, usuarioId);
        vinculacion.setDocumentoAcreditacionUrl(null);
        vinculacion.setEstatusAprobacion(EstatusAprobacion.RECHAZADO);
        vinculacion.setMotivoRechazo("Solicitud cancelada voluntariamente por el usuario solicitante.");
        vinculacion.setEsFavorita(false);
        vinculacion.setUpdatedBy(usuarioId);

        UsuarioCasaEntity saved = usuarioCasaRepository.save(vinculacion);
        log.info("Paso 3/4 - Solicitud cancelada con éxito. id={}", saved.getId());

        notificarCancelacionSolicitud(saved, duenoPrincipal.orElse(null), tenantId);
        log.info("Paso 4/4 - Notificación de cancelación de solicitud despachada. id={}", saved.getId());

        return enriquecerDetalle(saved);
    }

    @Override
    @Transactional
    public UsuarioCasaResponseDTO actualizarVinculacion(UUID vinculacionId, UsuarioCasaActualizacionRequestDTO requestDTO,
                                                       String tenantId, UUID usuarioEjecutor, boolean esAdmin) {
        log.debug("Paso 1/3 - Actualizando datos de vinculación. id={}, tenantId={}", vinculacionId, tenantId);

        UsuarioCasaEntity vinculacion = usuarioCasaRepository.findByTenantIdAndId(tenantId, vinculacionId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_VINC_NOT_FOUND));

        if (!esAdmin) {
            Optional<UsuarioCasaEntity> duenoPrincipal = usuarioCasaRepository.findPropietarioPrincipalActivo(
                    tenantId, vinculacion.getCasa().getId(), ESTATUS_APROBADOS);
            if (duenoPrincipal.isEmpty() || !duenoPrincipal.get().getUsuarioId().equals(usuarioEjecutor)) {
                throw new CondominioException(CondominioErrorCode.ERR_VINC_NO_AUTORIZADO_APROBAR);
            }
        }

        TipoRelacionUsuario relacionAnterior = vinculacion.getTipoRelacion();
        boolean estabaAprobada = ESTATUS_APROBADOS.contains(vinculacion.getEstatusAprobacion());

        vinculacion.setTipoRelacion(requestDTO.tipoRelacion());

        if (requestDTO.esPropietarioPrincipal() != null) {
            if (Boolean.TRUE.equals(requestDTO.esPropietarioPrincipal())) {
                Optional<UsuarioCasaEntity> propietarioActual = usuarioCasaRepository.findPropietarioPrincipalActivo(
                        tenantId, vinculacion.getCasa().getId(), ESTATUS_APROBADOS);
                propietarioActual.ifPresent(p -> {
                    if (!p.getId().equals(vinculacion.getId())) {
                        p.setEsPropietarioPrincipal(false);
                        p.setUpdatedBy(usuarioEjecutor);
                        usuarioCasaRepository.save(p);
                    }
                });
                vinculacion.setEsPropietarioPrincipal(true);
            } else {
                vinculacion.setEsPropietarioPrincipal(false);
            }
        }

        if (requestDTO.documentoAcreditacionUrl() != null) {
            String docAnterior = vinculacion.getDocumentoAcreditacionUrl();
            String docNuevo = requestDTO.documentoAcreditacionUrl().trim();
            if (docAnterior != null && !docAnterior.isBlank() && !docAnterior.equals(docNuevo)) {
                purgarDocumentoAcreditacionStorage(docAnterior, tenantId, usuarioEjecutor);
            }
            vinculacion.setDocumentoAcreditacionUrl(!docNuevo.isBlank() ? docNuevo : null);
        }

        vinculacion.setUpdatedBy(usuarioEjecutor);
        UsuarioCasaEntity saved = usuarioCasaRepository.save(vinculacion);

        if (estabaAprobada && roleSyncService != null) {
            sincronizarCambioRelacionPropietario(saved, relacionAnterior, tenantId);
        }

        log.info("Paso 3/3 - Vinculación de residente actualizada exitosamente. id={}", saved.getId());
        return enriquecerDetalle(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UsuarioCasaResponseDTO> listarSolicitudesPendientes(String tenantId, Pageable pageable) {
        int pageNum = (pageable != null && pageable.isPaged()) ? pageable.getPageNumber() : 0;
        log.debug("Paso 1/2 - Consultando solicitudes pendientes. tenantId={}, page={}", tenantId, pageNum);
        Page<UsuarioCasaEntity> page = usuarioCasaRepository.findByTenantIdAndEstatusAprobacion(
                tenantId, EstatusAprobacion.PENDIENTE, pageable);
        log.info("Paso 2/2 - Solicitudes pendientes obtenidas. totalElementos={}", page.getTotalElements());
        return enriquecerPagina(page);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UsuarioCasaResponseDTO> listarSolicitudesPendientes(
            String tenantId,
            UUID casaId,
            String vivienda,
            String solicitante,
            String contacto,
            EstatusAprobacion estatus,
            TipoRelacionUsuario tipoRelacion,
            LocalDate fechaInicio,
            LocalDate fechaFin,
            String search,
            Pageable pageable
    ) {
        return listarSolicitudesPendientes(
                tenantId,
                null,
                true,
                casaId,
                vivienda,
                solicitante,
                contacto,
                estatus,
                tipoRelacion,
                fechaInicio,
                fechaFin,
                search,
                pageable
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UsuarioCasaResponseDTO> listarSolicitudesPendientes(
            String tenantId,
            UUID usuarioConsultante,
            boolean esAdmin,
            UUID casaId,
            String vivienda,
            String solicitante,
            String contacto,
            EstatusAprobacion estatus,
            TipoRelacionUsuario tipoRelacion,
            LocalDate fechaInicio,
            LocalDate fechaFin,
            String search,
            Pageable pageable
    ) {
        String cleanVivienda = limpiarFiltroTexto(vivienda);
        String cleanSolicitante = limpiarFiltroTexto(solicitante);
        String cleanContacto = limpiarFiltroTexto(contacto);
        String cleanSearch = limpiarFiltroTexto(search);

        List<UUID> casasPermitidas = null;
        if (!esAdmin) {
            casasPermitidas = usuarioCasaRepository.findCasaIdsPropietarioPrincipalActivo(
                    tenantId, usuarioConsultante, ESTATUS_APROBADOS);
            if (casasPermitidas == null || casasPermitidas.isEmpty()) {
                log.debug("Usuario {} no es propietario principal de ninguna casa activa; retornando página vacía de solicitudes.",
                        usuarioConsultante);
                return pageable != null ? Page.empty(pageable) : Page.empty();
            }
            if (casaId != null && !casasPermitidas.contains(casaId)) {
                log.warn("Bloqueo BOLA: el propietario {} intentó consultar solicitudes de casa ajena {}", usuarioConsultante, casaId);
                return pageable != null ? Page.empty(pageable) : Page.empty();
            }
        }

        boolean sinFiltrosAdicionales = esAdmin
                && casaId == null
                && cleanVivienda == null
                && cleanSolicitante == null
                && cleanContacto == null
                && (estatus == null || estatus == EstatusAprobacion.PENDIENTE)
                && tipoRelacion == null
                && fechaInicio == null
                && fechaFin == null
                && cleanSearch == null;

        if (sinFiltrosAdicionales) {
            return listarSolicitudesPendientes(tenantId, pageable);
        }

        EstatusAprobacion estatusEfectivo = (estatus != null) ? estatus : EstatusAprobacion.PENDIENTE;
        OffsetDateTime[] rangoFechas = normalizarRangoFechasSolicitud(fechaInicio, fechaFin);
        OffsetDateTime desde = rangoFechas[0];
        OffsetDateTime hasta = rangoFechas[1];

        int pageNum = (pageable != null && pageable.isPaged()) ? pageable.getPageNumber() : 0;
        log.debug("Paso 1/3 - Consultando solicitudes con filtros. tenantId={}, esAdmin={}, estatus={}, casaId={}, vivienda={}, solicitante={}, contacto={}, tipoRelacion={}, desde={}, hasta={}, search={}, page={}",
                tenantId, esAdmin, estatusEfectivo, casaId, cleanVivienda, cleanSolicitante, cleanContacto, tipoRelacion, desde, hasta, cleanSearch, pageNum);

        boolean requiereFiltroEnMemoriaM2M = (cleanSearch != null || cleanSolicitante != null || cleanContacto != null);
        final List<UUID> scopeCasas = casasPermitidas;

        if (!requiereFiltroEnMemoriaM2M) {
            Page<UsuarioCasaEntity> page = (scopeCasas == null)
                    ? usuarioCasaRepository.findSolicitudesConFiltros(
                            tenantId, estatusEfectivo, casaId, cleanVivienda, tipoRelacion, desde, hasta, pageable)
                    : usuarioCasaRepository.findSolicitudesConFiltrosPorCasas(
                            tenantId, scopeCasas, estatusEfectivo, casaId, cleanVivienda, tipoRelacion, desde, hasta, pageable);
            log.info("Paso 3/3 - Solicitudes filtradas en BD obtenidas exitosamente. totalElementos={}", page.getTotalElements());
            return enriquecerPagina(page);
        }

        Sort sortEfectivo = (pageable != null && pageable.getSort().isSorted())
                ? pageable.getSort()
                : Sort.by(Sort.Direction.DESC, TypedPropertyPath.of(UsuarioCasaEntity::getCreatedAt));
        Pageable batchPageable = PageRequest.of(0, MAX_HYBRID_SEARCH_BATCH, sortEfectivo);

        Page<UsuarioCasaEntity> rawPage = (scopeCasas == null)
                ? usuarioCasaRepository.findSolicitudesConFiltros(
                        tenantId, estatusEfectivo, casaId, cleanVivienda, tipoRelacion, desde, hasta, batchPageable)
                : usuarioCasaRepository.findSolicitudesConFiltrosPorCasas(
                        tenantId, scopeCasas, estatusEfectivo, casaId, cleanVivienda, tipoRelacion, desde, hasta, batchPageable);

        Page<UsuarioCasaResponseDTO> enrichedPage = enriquecerPagina(rawPage);
        List<UsuarioCasaResponseDTO> filtrados = enrichedPage.getContent().stream()
                .filter(dto -> coincideFiltroSolicitud(dto, cleanSolicitante, cleanContacto, cleanSearch))
                .toList();

        if (pageable == null || pageable.isUnpaged()) {
            log.info("Paso 3/3 - Solicitudes filtradas (búsqueda híbrida M2M) obtenidas. totalElementos={}", filtrados.size());
            return new PageImpl<>(filtrados);
        }

        int total = filtrados.size();
        int start = Math.min((int) pageable.getOffset(), total);
        int end = Math.min(start + pageable.getPageSize(), total);
        List<UsuarioCasaResponseDTO> pageContent = filtrados.subList(start, end);

        log.info("Paso 3/3 - Solicitudes filtradas (búsqueda híbrida M2M) obtenidas. totalFiltrados={}, paginaActual={}",
                total, pageContent.size());
        return new PageImpl<>(pageContent, pageable, total);
    }

    private String limpiarFiltroTexto(String valor) {
        return (valor != null && !valor.isBlank()) ? valor.trim() : null;
    }

    private boolean coincideFiltroSolicitud(UsuarioCasaResponseDTO dto, String solicitante, String contacto, String search) {
        if (dto == null) {
            return false;
        }
        UserSummaryDTO u = dto.usuario();

        if (solicitante != null) {
            String term = solicitante.toLowerCase(Locale.ROOT);
            boolean matchSolicitante = contieneTexto(u != null ? u.nombreCompleto() : null, term)
                    || contieneTexto(u != null ? u.nombre() : null, term)
                    || contieneTexto(u != null ? u.apellido() : null, term)
                    || contieneTexto(u != null ? u.username() : null, term);
            if (!matchSolicitante) {
                return false;
            }
        }

        if (contacto != null) {
            String term = contacto.toLowerCase(Locale.ROOT);
            boolean matchContacto = contieneTexto(u != null ? u.email() : null, term)
                    || contieneTexto(u != null ? u.telefono() : null, term);
            if (!matchContacto) {
                return false;
            }
        }

        if (search != null) {
            String term = search.toLowerCase(Locale.ROOT);
            boolean matchGeneral = contieneTexto(dto.numeroCasa(), term)
                    || contieneTexto(dto.calleManzana(), term)
                    || contieneTexto(dto.tipoRelacion() != null ? dto.tipoRelacion().name() : null, term)
                    || contieneTexto(dto.estatusAprobacion() != null ? dto.estatusAprobacion().name() : null, term)
                    || contieneTexto(u != null ? u.nombreCompleto() : null, term)
                    || contieneTexto(u != null ? u.nombre() : null, term)
                    || contieneTexto(u != null ? u.apellido() : null, term)
                    || contieneTexto(u != null ? u.username() : null, term)
                    || contieneTexto(u != null ? u.email() : null, term)
                    || contieneTexto(u != null ? u.telefono() : null, term);
            if (!matchGeneral) {
                return false;
            }
        }

        return true;
    }

    private boolean contieneTexto(String campo, String terminoMinusculas) {
        return campo != null && campo.toLowerCase(Locale.ROOT).contains(terminoMinusculas);
    }

    private OffsetDateTime[] normalizarRangoFechasSolicitud(LocalDate fechaInicio, LocalDate fechaFin) {
        if (fechaInicio == null && fechaFin == null) {
            return new OffsetDateTime[]{null, null};
        }
        LocalDate inicio = fechaInicio;
        LocalDate fin = fechaFin;
        if (inicio != null && fin != null && inicio.isAfter(fin)) {
            LocalDate temp = inicio;
            inicio = fin;
            fin = temp;
        }
        OffsetDateTime desde = (inicio != null)
                ? inicio.atStartOfDay(ZONA_HORARIA_CONDOMINIO).toOffsetDateTime()
                : null;
        OffsetDateTime hasta = (fin != null)
                ? fin.atTime(LocalTime.MAX).atZone(ZONA_HORARIA_CONDOMINIO).toOffsetDateTime()
                : null;
        return new OffsetDateTime[]{desde, hasta};
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UsuarioCasaResponseDTO> listarResidentesPorCasa(UUID casaId, EstatusAprobacion estatus, String tenantId,
                                                              UUID usuarioConsultante, boolean esAdmin, Pageable pageable) {
        log.debug("Paso 1/2 - Consultando residentes de casa. casaId={}, estatus={}, tenantId={}", casaId, estatus, tenantId);

        if (!esAdmin) {
            boolean perteneceACasa = usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                    tenantId, usuarioConsultante, casaId, ESTATUS_APROBADOS
            );
            if (!perteneceACasa) {
                log.warn("Usuario {} intentó consultar habitantes de casa ajena {}", usuarioConsultante, casaId);
                throw new CondominioException(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED);
            }
        }

        Set<EstatusAprobacion> estatusFiltrar = resolverEstatusConsulta(estatus);

        Page<UsuarioCasaEntity> page = usuarioCasaRepository.findByTenantIdAndCasaIdAndEstatusIn(
                tenantId, casaId, estatusFiltrar, pageable);

        log.info("Paso 2/2 - Residentes de la casa obtenidos. totalElementos={}", page.getTotalElements());
        return enriquecerPagina(page);
    }

    private Set<EstatusAprobacion> resolverEstatusConsulta(EstatusAprobacion estatus) {
        if (estatus == null) {
            return ESTATUS_APROBADOS;
        }
        return switch (estatus) {
            case PENDIENTE -> Set.of(EstatusAprobacion.PENDIENTE);
            case RECHAZADO, REVOCADO -> ESTATUS_RECHAZADOS_O_REVOCADOS;
            case APROBADO_DUENO, APROBADO_ADMIN -> ESTATUS_APROBADOS;
        };
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UsuarioCasaResponseDTO> listarMisCasas(String tenantId, UUID usuarioId, Pageable pageable) {
        log.debug("Paso 1/3 - Consultando casas activas o pendientes vinculadas al usuario. usuarioId={}, tenantId={}", usuarioId, tenantId);
        Page<UsuarioCasaEntity> page = usuarioCasaRepository.findByTenantIdAndUsuarioIdAndEstatusIn(
                tenantId, usuarioId, ESTATUS_ACTIVOS_O_PENDIENTES, pageable);

        if (page == null || page.isEmpty()) {
            return page != null ? page.map(UsuarioCasaResponseDTO::fromEntity) : Page.empty();
        }

        log.debug("Paso 2/3 - Resolviendo propietarios principales de las casas en batch.");
        Set<UUID> casaIds = page.getContent().stream()
                .map(uc -> uc.getCasa() != null ? uc.getCasa().getId() : null)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        List<UsuarioCasaEntity> propietariosEntities = usuarioCasaRepository.findPropietariosPrincipalesPorCasas(
                tenantId, casaIds, ESTATUS_APROBADOS
        );

        Map<UUID, UUID> casaToPropietarioUsuarioIdMap = propietariosEntities.stream()
                .filter(p -> p.getCasa() != null && p.getUsuarioId() != null)
                .collect(Collectors.toMap(p -> p.getCasa().getId(), UsuarioCasaEntity::getUsuarioId, (a, b) -> a));

        Set<UUID> ownerUserIds = casaToPropietarioUsuarioIdMap.values().stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<UUID, UserSummaryDTO> ownersMap = userDirectoryService.obtenerUsuariosPorLote(ownerUserIds);
        Map<UUID, BigDecimal> adeudosPorCasaMap = obtenerMapaAdeudosRealesPorCasas(tenantId, casaIds);

        log.info("Paso 3/3 - Mapeando respuesta enriquecida para 'Mis Casas'. totalCasas={}, propietariosResueltos={}",
                page.getTotalElements(), ownersMap.size());

        return page.map(entity -> {
            UUID casaId = entity.getCasa() != null ? entity.getCasa().getId() : null;
            UUID ownerUserId = casaId != null ? casaToPropietarioUsuarioIdMap.get(casaId) : null;
            UserSummaryDTO ownerSummary = (ownerUserId != null && ownersMap != null) ? ownersMap.get(ownerUserId) : null;
            BigDecimal totalAdeudoConsolidado = casaId != null ? adeudosPorCasaMap.get(casaId) : null;

            return UsuarioCasaResponseDTO.fromEntity(
                    entity,
                    null,
                    ownerSummary,
                    null,
                    totalAdeudoConsolidado
            );
        });
    }

    @Override
    @Transactional
    public UsuarioCasaResponseDTO marcarCasaFavorita(UUID vinculacionId, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/3 - Localizando vinculación para marcar como favorita. vinculacionId={}, tenantId={}, usuarioId={}",
                vinculacionId, tenantId, usuarioId);

        UsuarioCasaEntity vinculacion = usuarioCasaRepository.findByTenantIdAndId(tenantId, vinculacionId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_VINC_NOT_FOUND));

        if (!vinculacion.getUsuarioId().equals(usuarioId)) {
            log.warn("Usuario {} no autorizado para marcar como favorita la vinculación {}", usuarioId, vinculacionId);
            throw new CondominioException(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED);
        }

        if (!ESTATUS_ACTIVOS_O_PENDIENTES.contains(vinculacion.getEstatusAprobacion())) {
            log.warn("La vinculación {} se encuentra en estatus {}, no puede ser marcada como favorita",
                    vinculacionId, vinculacion.getEstatusAprobacion());
            throw new CondominioException(CondominioErrorCode.ERR_VINC_CASA_NO_APROBADA_FAVORITA);
        }

        log.debug("Paso 2/3 - Desmarcando favoritas previas y asignando nueva favorita.");
        usuarioCasaRepository.desmarcarTodasFavoritasDelUsuario(tenantId, usuarioId);

        vinculacion.setEsFavorita(true);
        vinculacion.setUpdatedBy(usuarioId);
        UsuarioCasaEntity saved = usuarioCasaRepository.save(vinculacion);

        log.info("Paso 3/3 - Casa marcada como favorita exitosamente. vinculacionId={}, usuarioId={}", vinculacionId, usuarioId);
        return enriquecerDetalle(saved);
    }

    @Override
    @Transactional
    public void revocarAccesoResidente(UUID vinculacionId, String tenantId, UUID usuarioEjecutor, boolean esAdmin) {
        log.debug("Paso 1/3 - Localizando vinculación para revocar acceso. id={}, tenantId={}", vinculacionId, tenantId);

        UsuarioCasaEntity vinculacion = usuarioCasaRepository.findByTenantIdAndId(tenantId, vinculacionId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_VINC_NOT_FOUND));

        if (!esAdmin) {
            Optional<UsuarioCasaEntity> duenoPrincipal = usuarioCasaRepository.findPropietarioPrincipalActivo(
                    tenantId, vinculacion.getCasa().getId(), ESTATUS_APROBADOS);
            if (duenoPrincipal.isEmpty() || !duenoPrincipal.get().getUsuarioId().equals(usuarioEjecutor)) {
                throw new CondominioException(CondominioErrorCode.ERR_VINC_NO_AUTORIZADO_APROBAR);
            }
        }

        boolean eraPropietarioAprobado = vinculacion.getTipoRelacion() == TipoRelacionUsuario.PROPIETARIO
                && ESTATUS_APROBADOS.contains(vinculacion.getEstatusAprobacion());

        purgarDocumentoAcreditacionStorage(vinculacion.getDocumentoAcreditacionUrl(), tenantId, usuarioEjecutor);
        vinculacion.setDocumentoAcreditacionUrl(null);
        vinculacion.setEstatusAprobacion(EstatusAprobacion.REVOCADO);
        vinculacion.setEsFavorita(false);
        vinculacion.setUpdatedBy(usuarioEjecutor);
        UsuarioCasaEntity saved = usuarioCasaRepository.save(vinculacion);

        log.info("Paso 2/3 - Acceso a la casa revocado exitosamente. vinculacionId={}", vinculacionId);
        M2mRoleSyncResponseDTO syncResult = null;
        if (eraPropietarioAprobado && roleSyncService != null) {
            long casasRestantes = usuarioCasaRepository.countCasasActivasComoPropietario(
                    tenantId, saved.getUsuarioId(), TipoRelacionUsuario.PROPIETARIO, ESTATUS_APROBADOS);
            if (casasRestantes == 0) {
                syncResult = roleSyncService.sincronizarDegradacionPropietario(
                        tenantId,
                        saved.getUsuarioId(),
                        "ULTIMA_CASA_PROPIETARIO_DESVINCULADA"
                );
            } else {
                log.debug("Usuario {} conserva {} vivienda(s) activa(s) como PROPIETARIO; se mantiene su rol en oauth2-ms.",
                        saved.getUsuarioId(), casasRestantes);
            }
        }

        notificarRevocacionAcceso(saved, tenantId, syncResult);
        log.info("Paso 3/3 - Notificación de revocación de acceso emitida. vinculacionId={}", vinculacionId);
    }

    @Override
    @Transactional
    public FileDownloadDTO descargarDocumentoAcreditacion(UUID vinculacionId, String tenantId,
                                                          UUID usuarioConsultante, boolean esAdmin, String clientIp) {
        log.debug("Paso 1/3 - Validando existencia y permisos para descargar documento de acreditación. vinculacionId={}, usuario={}, esAdmin={}",
                vinculacionId, usuarioConsultante, esAdmin);

        UsuarioCasaEntity vinculacion = usuarioCasaRepository.findByTenantIdAndId(tenantId, vinculacionId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_VINC_NOT_FOUND));

        boolean esPropioSolicitante = usuarioConsultante != null && usuarioConsultante.equals(vinculacion.getUsuarioId());
        if (!esAdmin && !esPropioSolicitante) {
            UUID casaId = vinculacion.getCasa() != null ? vinculacion.getCasa().getId() : null;
            Optional<UsuarioCasaEntity> duenoPrincipal = (casaId != null)
                    ? usuarioCasaRepository.findPropietarioPrincipalActivo(tenantId, casaId, ESTATUS_APROBADOS)
                    : Optional.empty();
            boolean esDuenoDeLaCasa = duenoPrincipal.isPresent()
                    && usuarioConsultante != null
                    && usuarioConsultante.equals(duenoPrincipal.get().getUsuarioId());
            if (!esDuenoDeLaCasa) {
                log.warn("Bloqueo BOLA: usuario {} intentó descargar el documento de acreditación de la vinculación {} sin autorización.",
                        usuarioConsultante, vinculacionId);
                throw new CondominioException(CondominioErrorCode.ERR_GENR_TENANT_ACCESS_DENIED);
            }
        }

        String docRef = vinculacion.getDocumentoAcreditacionUrl();
        if (docRef == null || docRef.isBlank()) {
            log.warn("La vinculación {} no tiene documento de acreditación adjunto.", vinculacionId);
            throw new FileStorageException(FileErrorCode.ERR_FILE_NOT_FOUND,
                    "La vinculación no cuenta con un documento de acreditación adjunto.");
        }

        log.debug("Paso 2/3 - Obteniendo documento de acreditación desde storage R2.");
        FileDownloadDTO fileDownload = fileStorageService.downloadFileByReference(
                docRef,
                tenantId,
                usuarioConsultante != null ? usuarioConsultante.toString() : "SYSTEM",
                clientIp
        );

        log.info("Paso 3/3 - Documento de acreditación entregado exitosamente. vinculacionId={}, sizeBytes={}",
                vinculacionId, fileDownload.sizeBytes());
        return fileDownload;
    }

    private void purgarDocumentoAcreditacionStorage(String documentoUrl, String tenantId, UUID usuarioEjecutor) {
        if (fileStorageService == null || documentoUrl == null || documentoUrl.isBlank()) {
            return;
        }
        String userIdStr = usuarioEjecutor != null ? usuarioEjecutor.toString() : "SYSTEM";
        log.debug("Purgando documento de acreditación en Cloudflare R2. url={}", documentoUrl);
        try {
            fileStorageService.deleteFileByUrl(documentoUrl.trim(), true, tenantId, userIdStr, "127.0.0.1");
        } catch (Exception e) {
            log.warn("No se pudo eliminar el documento de acreditación del storage R2 ({}): {}", documentoUrl, e.getMessage());
        }
    }

    private Page<UsuarioCasaResponseDTO> enriquecerPagina(Page<UsuarioCasaEntity> page) {
        if (page == null || page.isEmpty()) {
            return page != null ? page.map(UsuarioCasaResponseDTO::fromEntity) : Page.empty();
        }

        Set<UUID> userIds = page.getContent().stream()
                .flatMap(entity -> Stream.of(entity.getUsuarioId(), entity.getAprobadoPorUsuarioId()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<UUID, UserSummaryDTO> usuariosMap = userDirectoryService.obtenerUsuariosPorLote(userIds);
        String tenantId = page.getContent().stream()
                .map(UsuarioCasaEntity::getTenantId)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
        Set<UUID> casaIds = page.getContent().stream()
                .filter(entity -> ESTATUS_APROBADOS.contains(entity.getEstatusAprobacion()))
                .map(entity -> entity.getCasa() != null ? entity.getCasa().getId() : null)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, BigDecimal> adeudosPorCasaMap = obtenerMapaAdeudosRealesPorCasas(tenantId, casaIds);

        return page.map(entity -> {
            UserSummaryDTO usuario = (entity.getUsuarioId() != null && usuariosMap != null)
                    ? usuariosMap.get(entity.getUsuarioId())
                    : null;
            UserSummaryDTO aprobador = (entity.getAprobadoPorUsuarioId() != null && usuariosMap != null)
                    ? usuariosMap.get(entity.getAprobadoPorUsuarioId())
                    : null;
            UUID casaId = entity.getCasa() != null ? entity.getCasa().getId() : null;
            BigDecimal totalAdeudoConsolidado = casaId != null ? adeudosPorCasaMap.get(casaId) : null;
            return UsuarioCasaResponseDTO.fromEntity(entity, usuario, aprobador, totalAdeudoConsolidado);
        });
    }

    private UsuarioCasaResponseDTO enriquecerDetalle(UsuarioCasaEntity entity) {
        if (entity == null) {
            return null;
        }
        UserSummaryDTO usuario = entity.getUsuarioId() != null
                ? userDirectoryService.obtenerUsuarioPorId(entity.getUsuarioId())
                : null;
        UserSummaryDTO aprobador = entity.getAprobadoPorUsuarioId() != null
                ? userDirectoryService.obtenerUsuarioPorId(entity.getAprobadoPorUsuarioId())
                : null;
        BigDecimal totalAdeudoConsolidado = null;
        if (entity.getCasa() != null
                && entity.getCasa().getId() != null
                && entity.getTenantId() != null
                && ESTATUS_APROBADOS.contains(entity.getEstatusAprobacion())) {
            totalAdeudoConsolidado = cargoCasaRepository.sumMontoPendientePorCasa(
                    entity.getTenantId(),
                    entity.getCasa().getId(),
                    ESTATUS_CARGOS_PENDIENTES
            );
        }
        return UsuarioCasaResponseDTO.fromEntity(entity, usuario, aprobador, totalAdeudoConsolidado);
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

    private void notificarNuevaSolicitud(UsuarioCasaEntity solicitud, UsuarioCasaEntity duenoPrincipal, String tenantId) {
        try {
            String casaNumero = (solicitud.getCasa() != null) ? solicitud.getCasa().getNumeroIdentificador() : "";
            String destinatarioId = duenoPrincipal != null ? duenoPrincipal.getUsuarioId().toString() : null;

            UserSummaryDTO solicitante = userDirectoryService.obtenerUsuarioPorId(solicitud.getUsuarioId());
            String nombreSolicitante = (solicitante != null && solicitante.nombreCompleto() != null && !solicitante.nombreCompleto().isBlank())
                    ? solicitante.nombreCompleto()
                    : "Un usuario";

            Map<String, Object> metadatos = new java.util.HashMap<>();
            metadatos.put("codigoEvento", CodigoEventoNotificacion.SOLICITUD_ACCESO_NUEVA.name());
            metadatos.put("solicitudId", solicitud.getId() != null ? solicitud.getId().toString() : "");
            metadatos.put("casaId", (solicitud.getCasa() != null && solicitud.getCasa().getId() != null)
                    ? solicitud.getCasa().getId().toString()
                    : "");
            metadatos.put("solicitante", nombreSolicitante);
            metadatos.put("casaNumero", casaNumero);
            metadatos.put("tipoRelacion", solicitud.getTipoRelacion() != null ? solicitud.getTipoRelacion().name() : "");
            metadatos.put("accionUrl", "/casas/solicitudes");
            metadatos.put("accionTexto", "Revisar Solicitud");
            metadatos.put("accionTipo", "NAVIGATE");

            NotificationRequestDTO notif = NotificationRequestDTO.builder()
                    .titulo("Nueva solicitud de acceso a " + casaNumero)
                    .contenido(String.format("%s ha solicitado vincularse a la %s como %s.", nombreSolicitante, casaNumero, solicitud.getTipoRelacion()))
                    .tipo(TipoNotificacion.SOLICITUD.name())
                    .canal("WEBSOCKET")
                    .usuarioDestinoId(destinatarioId)
                    .rolDestino(destinatarioId == null ? "ADMIN" : null)
                    .esBroadcast(false)
                    .metadatos(metadatos)
                    .build();

            notificationService.sendNotification(notif, tenantId, "SYSTEM");
        } catch (Exception e) {
            log.warn("No se pudo despachar la notificación de solicitud de residente: {}", e.getMessage());
        }
    }

    private void sincronizarCambioRelacionPropietario(UsuarioCasaEntity saved, TipoRelacionUsuario relacionAnterior, String tenantId) {
        if (relacionAnterior != TipoRelacionUsuario.PROPIETARIO && saved.getTipoRelacion() == TipoRelacionUsuario.PROPIETARIO) {
            M2mRoleSyncResponseDTO syncResult = roleSyncService.sincronizarPromocionPropietario(
                    tenantId,
                    saved.getUsuarioId(),
                    "ACTUALIZACION_RELACION_A_PROPIETARIO"
            );
            if (syncResult != null && Boolean.TRUE.equals(syncResult.changed())) {
                notificarPromocionPropietario(saved, tenantId);
            }
        } else if (relacionAnterior == TipoRelacionUsuario.PROPIETARIO && saved.getTipoRelacion() != TipoRelacionUsuario.PROPIETARIO) {
            long casasRestantes = usuarioCasaRepository.countCasasActivasComoPropietario(
                    tenantId, saved.getUsuarioId(), TipoRelacionUsuario.PROPIETARIO, ESTATUS_APROBADOS);
            if (casasRestantes == 0) {
                roleSyncService.sincronizarDegradacionPropietario(
                        tenantId,
                        saved.getUsuarioId(),
                        "CAMBIO_RELACION_DEJO_DE_SER_PROPIETARIO"
                );
            } else {
                log.debug("Usuario {} conserva {} vivienda(s) activa(s) como PROPIETARIO tras cambio de relación; se mantiene su rol.",
                        saved.getUsuarioId(), casasRestantes);
            }
        }
    }

    private void notificarPromocionPropietario(UsuarioCasaEntity vinculacion, String tenantId) {
        try {
            String casaNumero = (vinculacion.getCasa() != null) ? vinculacion.getCasa().getNumeroIdentificador() : "";
            Map<String, Object> metadatos = new HashMap<>();
            metadatos.put("codigoEvento", CodigoEventoNotificacion.SOLICITUD_ACCESO_APROBADA.name());
            metadatos.put("solicitudId", vinculacion.getId() != null ? vinculacion.getId().toString() : "");
            metadatos.put("casaId", (vinculacion.getCasa() != null && vinculacion.getCasa().getId() != null)
                    ? vinculacion.getCasa().getId().toString()
                    : "");
            metadatos.put("casaNumero", casaNumero);
            metadatos.put("rolActualizado", true);
            metadatos.put("requiereRefreshSesion", true);
            metadatos.put("nuevoRol", "PROPIETARIO");
            metadatos.put("accionUrl", "/");
            metadatos.put("accionTexto", "Actualizar Vista");
            metadatos.put("accionTipo", "NAVIGATE");

            NotificationRequestDTO notif = NotificationRequestDTO.builder()
                    .titulo("¡Ahora eres Propietario en " + casaNumero + "!")
                    .contenido(String.format("Tu relación en %s ha sido actualizada a PROPIETARIO con nuevos permisos de administración de tu vivienda.", casaNumero))
                    .tipo(TipoNotificacion.SUCCESS.name())
                    .canal("WEBSOCKET")
                    .usuarioDestinoId(vinculacion.getUsuarioId() != null ? vinculacion.getUsuarioId().toString() : null)
                    .esBroadcast(false)
                    .metadatos(metadatos)
                    .build();

            notificationService.sendNotification(notif, tenantId, "SYSTEM");
        } catch (Exception e) {
            log.warn("No se pudo despachar la notificación de promoción a propietario: {}", e.getMessage());
        }
    }

    private void notificarResolucionSolicitud(UsuarioCasaEntity solicitud, String tenantId, M2mRoleSyncResponseDTO syncResult) {
        try {
            boolean aprobada = solicitud.getEstatusAprobacion() == EstatusAprobacion.APROBADO_DUENO
                    || solicitud.getEstatusAprobacion() == EstatusAprobacion.APROBADO_ADMIN;

            String casaNumero = (solicitud.getCasa() != null) ? solicitud.getCasa().getNumeroIdentificador() : "";
            String titulo = aprobada ? "¡Solicitud de acceso aprobada!" : "Solicitud de acceso no aprobada";
            String mensaje = aprobada
                    ? String.format("Tu solicitud para acceder a %s ha sido aprobada exitosamente.", casaNumero)
                    : String.format("Tu solicitud para acceder a %s ha sido rechazada. Motivo: %s", casaNumero, solicitud.getMotivoRechazo() != null ? solicitud.getMotivoRechazo() : "No especificado");

            CodigoEventoNotificacion codigoEvento = aprobada
                    ? CodigoEventoNotificacion.SOLICITUD_ACCESO_APROBADA
                    : CodigoEventoNotificacion.SOLICITUD_ACCESO_RECHAZADA;

            Map<String, Object> metadatos = new java.util.HashMap<>();
            metadatos.put("codigoEvento", codigoEvento.name());
            metadatos.put("solicitudId", solicitud.getId() != null ? solicitud.getId().toString() : "");
            metadatos.put("casaId", (solicitud.getCasa() != null && solicitud.getCasa().getId() != null)
                    ? solicitud.getCasa().getId().toString()
                    : "");
            metadatos.put("casaNumero", casaNumero);

            if (aprobada) {
                metadatos.put("accionUrl", "/");
                metadatos.put("accionTexto", "Ir al Inicio");
                metadatos.put("accionTipo", "NAVIGATE");
                boolean rolCambiado = syncResult != null && Boolean.TRUE.equals(syncResult.changed());
                metadatos.put("rolActualizado", rolCambiado);
                metadatos.put("requiereRefreshSesion", rolCambiado);
                if (rolCambiado) {
                    metadatos.put("nuevoRol", syncResult.syncedRole() != null ? syncResult.syncedRole() : "PROPIETARIO");
                }
            } else if (solicitud.getMotivoRechazo() != null) {
                metadatos.put("motivoRechazo", solicitud.getMotivoRechazo());
            }

            NotificationRequestDTO notif = NotificationRequestDTO.builder()
                    .titulo(titulo)
                    .contenido(mensaje)
                    .tipo(aprobada ? TipoNotificacion.SUCCESS.name() : TipoNotificacion.ERROR.name())
                    .canal("WEBSOCKET")
                    .usuarioDestinoId(solicitud.getUsuarioId() != null ? solicitud.getUsuarioId().toString() : null)
                    .esBroadcast(false)
                    .metadatos(metadatos)
                    .build();

            notificationService.sendNotification(notif, tenantId, "SYSTEM");
        } catch (Exception e) {
            log.warn("No se pudo despachar la notificación de resolución: {}", e.getMessage());
        }
    }

    private void notificarCancelacionSolicitud(UsuarioCasaEntity solicitud, UsuarioCasaEntity duenoPrincipal, String tenantId) {
        try {
            String casaNumero = (solicitud.getCasa() != null) ? solicitud.getCasa().getNumeroIdentificador() : "";
            String destinatarioId = duenoPrincipal != null ? duenoPrincipal.getUsuarioId().toString() : null;

            UserSummaryDTO solicitante = userDirectoryService.obtenerUsuarioPorId(solicitud.getUsuarioId());
            String nombreSolicitante = (solicitante != null && solicitante.nombreCompleto() != null && !solicitante.nombreCompleto().isBlank())
                    ? solicitante.nombreCompleto()
                    : "Un usuario";

            Map<String, Object> metadatos = new java.util.HashMap<>();
            metadatos.put("codigoEvento", CodigoEventoNotificacion.SOLICITUD_ACCESO_CANCELADA.name());
            metadatos.put("solicitudId", solicitud.getId() != null ? solicitud.getId().toString() : "");
            metadatos.put("casaId", (solicitud.getCasa() != null && solicitud.getCasa().getId() != null)
                    ? solicitud.getCasa().getId().toString()
                    : "");
            metadatos.put("casaNumero", casaNumero);
            metadatos.put("solicitante", nombreSolicitante);

            NotificationRequestDTO notif = NotificationRequestDTO.builder()
                    .titulo("Solicitud cancelada en " + casaNumero)
                    .contenido(String.format("%s ha cancelado su solicitud de vinculación a %s.", nombreSolicitante, casaNumero))
                    .tipo(TipoNotificacion.INFO.name())
                    .canal("WEBSOCKET")
                    .usuarioDestinoId(destinatarioId)
                    .rolDestino(destinatarioId == null ? "ADMIN" : null)
                    .esBroadcast(false)
                    .metadatos(metadatos)
                    .build();

            notificationService.sendNotification(notif, tenantId, "SYSTEM");
        } catch (Exception e) {
            log.warn("No se pudo despachar la notificación de cancelación de solicitud: {}", e.getMessage());
        }
    }

    private void notificarRevocacionAcceso(UsuarioCasaEntity vinculacion, String tenantId, M2mRoleSyncResponseDTO syncResult) {
        try {
            String casaNumero = (vinculacion.getCasa() != null) ? vinculacion.getCasa().getNumeroIdentificador() : "";
            Map<String, Object> metadatos = new java.util.HashMap<>();
            metadatos.put("codigoEvento", CodigoEventoNotificacion.ACCESO_REVOCADO.name());
            metadatos.put("solicitudId", vinculacion.getId() != null ? vinculacion.getId().toString() : "");
            metadatos.put("casaId", (vinculacion.getCasa() != null && vinculacion.getCasa().getId() != null)
                    ? vinculacion.getCasa().getId().toString()
                    : "");
            metadatos.put("casaNumero", casaNumero);
            if (syncResult != null && Boolean.TRUE.equals(syncResult.changed())) {
                metadatos.put("rolActualizado", true);
                metadatos.put("sesionRevocada", Boolean.TRUE.equals(syncResult.sessionRevoked()));
            }

            NotificationRequestDTO notif = NotificationRequestDTO.builder()
                    .titulo("Acceso revocado a " + casaNumero)
                    .contenido(String.format("Tu acceso a %s ha sido revocado.", casaNumero))
                    .tipo(TipoNotificacion.ERROR.name())
                    .canal("WEBSOCKET")
                    .usuarioDestinoId(vinculacion.getUsuarioId() != null ? vinculacion.getUsuarioId().toString() : null)
                    .esBroadcast(false)
                    .metadatos(metadatos)
                    .build();

            notificationService.sendNotification(notif, tenantId, "SYSTEM");
        } catch (Exception e) {
            log.warn("No se pudo despachar la notificación de revocación de acceso: {}", e.getMessage());
        }
    }
}
