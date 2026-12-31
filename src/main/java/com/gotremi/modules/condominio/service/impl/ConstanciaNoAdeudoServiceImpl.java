package com.gotremi.modules.condominio.service.impl;

import com.gotremi.core.notification.dto.NotificationRequestDTO;
import com.gotremi.core.notification.dto.TipoNotificacion;
import com.gotremi.core.notification.service.NotificationService;
import com.gotremi.core.pdf.dto.TenantBrandingDTO;
import com.gotremi.core.pdf.service.PdfGeneratorService;
import com.gotremi.core.pdf.service.TenantBrandingService;
import com.gotremi.core.pdf.util.QrCodeSvgGenerator;
import com.gotremi.core.storage.dto.FileDownloadDTO;
import com.gotremi.core.storage.service.FileStorageService;
import com.gotremi.modules.condominio.dto.CargoCasaRequestDTO;
import com.gotremi.modules.condominio.dto.CargoCasaResponseDTO;
import com.gotremi.modules.condominio.dto.ConstanciaConfigDTO;
import com.gotremi.modules.condominio.dto.ConstanciaFirmanteDTO;
import com.gotremi.modules.condominio.dto.ConstanciaNoAdeudoResponseDTO;
import com.gotremi.modules.condominio.dto.ConstanciaResolucionDTO;
import com.gotremi.modules.condominio.dto.ConstanciaSolicitudRequestDTO;
import com.gotremi.modules.condominio.dto.ConstanciaVerificacionPublicaDTO;
import com.gotremi.modules.condominio.entity.CargoCasaEntity;
import com.gotremi.modules.condominio.entity.CasaEntity;
import com.gotremi.modules.condominio.entity.ConstanciaFirmanteEntity;
import com.gotremi.modules.condominio.entity.ConstanciaNoAdeudoConfigEntity;
import com.gotremi.modules.condominio.entity.ConstanciaNoAdeudoEntity;
import com.gotremi.modules.condominio.enums.CodigoEventoNotificacion;
import com.gotremi.modules.condominio.enums.EstatusAprobacion;
import com.gotremi.modules.condominio.enums.EstatusCargo;
import com.gotremi.modules.condominio.enums.EstatusCasa;
import com.gotremi.modules.condominio.enums.EstatusConstanciaNoAdeudo;
import com.gotremi.modules.condominio.enums.TipoCargo;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.CargoCasaRepository;
import com.gotremi.modules.condominio.repository.CasaRepository;
import com.gotremi.modules.condominio.repository.ConstanciaFirmanteRepository;
import com.gotremi.modules.condominio.repository.ConstanciaNoAdeudoConfigRepository;
import com.gotremi.modules.condominio.repository.ConstanciaNoAdeudoRepository;
import com.gotremi.modules.condominio.repository.UsuarioCasaRepository;
import com.gotremi.modules.condominio.service.CargoCasaService;
import com.gotremi.modules.condominio.service.ConstanciaNoAdeudoService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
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
public class ConstanciaNoAdeudoServiceImpl implements ConstanciaNoAdeudoService {

    private static final ZoneId ZONA_HORARIA_CONDOMINIO = ZoneId.of("America/Mexico_City");
    private static final Locale LOCALE_MX = Locale.forLanguageTag("es-MX");
    private static final DateTimeFormatter FECHA_LARGA_MX = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", LOCALE_MX);

    private static final List<EstatusAprobacion> ESTATUS_APROBADOS = List.of(
            EstatusAprobacion.APROBADO_ADMIN,
            EstatusAprobacion.APROBADO_DUENO
    );

    private static final List<EstatusCargo> ESTATUS_CARGO_CON_ADEUDO = List.of(
            EstatusCargo.PENDIENTE,
            EstatusCargo.PAGADO_PARCIAL,
            EstatusCargo.VENCIDO
    );

    private static final Set<EstatusConstanciaNoAdeudo> ESTATUS_EN_PROCESO = Set.of(
            EstatusConstanciaNoAdeudo.PENDIENTE_APROBACION,
            EstatusConstanciaNoAdeudo.APROBADA_PENDIENTE_PAGO
    );

    public static final List<String> PLACEHOLDERS_SOPORTADOS = List.of(
            "{{razonSocial}}",
            "{{rfc}}",
            "{{domicilioFiscal}}",
            "{{ciudadEstado}}",
            "{{telefonoContacto}}",
            "{{correoContacto}}",
            "{{nombrePropietario}}",
            "{{numeroCasa}}",
            "{{fechaEmision}}",
            "{{fechaCorte}}",
            "{{anioActual}}",
            "{{folio}}",
            "{{nombreFirmante}}",
            "{{cargoFirmante}}"
    );

    private static final String DEFAULT_CUERPO_PLANTILLA = """
            Por medio de la presente, la Asociación Civil {{razonSocial}}, con R.F.C. {{rfc}}, ubicada en {{domicilioFiscal}},

            Hace constar que, con base en los registros contables, el C. {{nombrePropietario}} en su carácter de propietario de la unidad privativa identificada como {{numeroCasa}} del citado condominio, se encuentra al corriente en el cumplimiento de sus obligaciones, no registrando adeudo alguno por concepto de cuotas de mantenimiento, multas, consumo de agua y cuotas extraordinarias, a favor del condominio al {{fechaCorte}}.

            La presente constancia se expide a petición del interesado para los fines legales y administrativos que estime convenientes, para ser presentada ante quien corresponda.

            Sin otro particular, quedamos a su disposición para cualquier información adicional que se requiera.""";

    private static final String DEFAULT_PIE_PAGINA =
            "Mayores informes al número de celular {{telefonoContacto}} y correo electrónico {{correoContacto}}";

    private final ConstanciaNoAdeudoConfigRepository configRepository;
    private final ConstanciaFirmanteRepository firmanteRepository;
    private final ConstanciaNoAdeudoRepository constanciaRepository;
    private final CasaRepository casaRepository;
    private final CargoCasaRepository cargoCasaRepository;
    private final CargoCasaService cargoCasaService;
    private final UsuarioCasaRepository usuarioCasaRepository;
    private final PdfGeneratorService pdfGeneratorService;
    private final TenantBrandingService tenantBrandingService;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;

    // ========================================================================
    // CONFIGURACIÓN Y PLANTILLA EDITABLE POR CONDOMINIO
    // ========================================================================

    @Override
    @Transactional(readOnly = true)
    public ConstanciaConfigDTO obtenerConfiguracion(String tenantId) {
        log.debug("Paso 1/1 - Consultando configuración de constancia de no adeudo. tenantId={}", tenantId);
        return configRepository.findByTenantId(tenantId)
                .map(this::toConfigDTO)
                .orElseGet(() -> construirConfigPorDefecto(tenantId));
    }

    @Override
    @Transactional
    public ConstanciaConfigDTO guardarConfiguracion(ConstanciaConfigDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/2 - Guardando configuración de constancia de no adeudo. tenantId={}", tenantId);
        ConstanciaNoAdeudoConfigEntity entity = configRepository.findByTenantId(tenantId)
                .orElseGet(() -> ConstanciaNoAdeudoConfigEntity.builder()
                        .tenantId(tenantId)
                        .createdBy(usuarioId)
                        .build());

        entity.setRazonSocial(dto.getRazonSocial().trim());
        entity.setRfc(trimToNull(dto.getRfc()));
        entity.setDomicilioFiscal(trimToNull(dto.getDomicilioFiscal()));
        entity.setCiudadEstado(dto.getCiudadEstado().trim());
        entity.setTelefonoContacto(trimToNull(dto.getTelefonoContacto()));
        entity.setCorreoContacto(trimToNull(dto.getCorreoContacto()));
        entity.setTituloDocumento(dto.getTituloDocumento().trim());
        entity.setCuerpoPlantilla(dto.getCuerpoPlantilla().trim());
        entity.setPiePagina(trimToNull(dto.getPiePagina()));
        entity.setCostoExpedicion(dto.getCostoExpedicion() != null ? dto.getCostoExpedicion() : BigDecimal.ZERO);
        entity.setUrlBaseVerificacion(trimToNull(dto.getUrlBaseVerificacion()));
        entity.setUpdatedBy(usuarioId);

        ConstanciaNoAdeudoConfigEntity saved = configRepository.save(entity);
        log.info("Paso 2/2 - Configuración de constancia guardada exitosamente. id={}, tenantId={}", saved.getId(), tenantId);
        return toConfigDTO(saved);
    }

    // ========================================================================
    // CATÁLOGO DE FIRMANTES (MESA DIRECTIVA)
    // ========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<ConstanciaFirmanteDTO> listarFirmantes(String tenantId, boolean soloActivos) {
        log.debug("Listando firmantes de constancias. tenantId={}, soloActivos={}", tenantId, soloActivos);
        List<ConstanciaFirmanteEntity> entities = soloActivos
                ? firmanteRepository.findByTenantIdAndActivoTrueOrderByEsPredeterminadoDescNombreCompletoAsc(tenantId)
                : firmanteRepository.findByTenantIdOrderByActivoDescEsPredeterminadoDescNombreCompletoAsc(tenantId);
        return entities.stream().map(this::toFirmanteDTO).toList();
    }

    @Override
    @Transactional
    public ConstanciaFirmanteDTO crearFirmante(ConstanciaFirmanteDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/2 - Creando firmante de constancia. tenantId={}, nombre={}", tenantId, dto.getNombreCompleto());
        boolean esPredeterminado = Boolean.TRUE.equals(dto.getEsPredeterminado());
        if (esPredeterminado) {
            firmanteRepository.desmarcarPredeterminados(tenantId, null);
        }

        ConstanciaFirmanteEntity entity = ConstanciaFirmanteEntity.builder()
                .tenantId(tenantId)
                .nombreCompleto(dto.getNombreCompleto().trim())
                .cargo(dto.getCargo().trim())
                .firmaImagenUrl(trimToNull(dto.getFirmaImagenUrl()))
                .esPredeterminado(esPredeterminado)
                .activo(dto.getActivo() != null ? dto.getActivo() : true)
                .createdBy(usuarioId)
                .build();

        ConstanciaFirmanteEntity saved = firmanteRepository.save(entity);
        log.info("Paso 2/2 - Firmante creado exitosamente. id={}, tenantId={}", saved.getId(), tenantId);
        return toFirmanteDTO(saved);
    }

    @Override
    @Transactional
    public ConstanciaFirmanteDTO actualizarFirmante(
            UUID firmanteId,
            ConstanciaFirmanteDTO dto,
            String tenantId,
            UUID usuarioId,
            String clientIp) {
        log.debug("Paso 1/3 - Buscando firmante para actualizar. firmanteId={}, tenantId={}", firmanteId, tenantId);
        ConstanciaFirmanteEntity entity = firmanteRepository.findByTenantIdAndId(tenantId, firmanteId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CNA_FIRMANTE_NOT_FOUND));

        String oldFirmaUrl = entity.getFirmaImagenUrl();
        String newFirmaUrl = trimToNull(dto.getFirmaImagenUrl());

        boolean esPredeterminado = Boolean.TRUE.equals(dto.getEsPredeterminado());
        if (esPredeterminado) {
            firmanteRepository.desmarcarPredeterminados(tenantId, firmanteId);
        }

        entity.setNombreCompleto(dto.getNombreCompleto().trim());
        entity.setCargo(dto.getCargo().trim());
        entity.setFirmaImagenUrl(newFirmaUrl);
        entity.setEsPredeterminado(esPredeterminado);
        if (dto.getActivo() != null) {
            entity.setActivo(dto.getActivo());
        }
        entity.setUpdatedBy(usuarioId);

        log.debug("Paso 2/3 - Persistiendo cambios de firmante. firmanteId={}", firmanteId);
        ConstanciaFirmanteEntity updated = firmanteRepository.saveAndFlush(entity);

        if (oldFirmaUrl != null && !Objects.equals(oldFirmaUrl, newFirmaUrl)) {
            programarLimpiezaStoragePostCommit(oldFirmaUrl, tenantId, usuarioId, clientIp);
        }

        log.info("Paso 3/3 - Firmante actualizado exitosamente. firmanteId={}", firmanteId);
        return toFirmanteDTO(updated);
    }

    @Override
    @Transactional
    public void eliminarFirmante(UUID firmanteId, String tenantId, UUID usuarioId, String clientIp) {
        log.debug("Paso 1/2 - Desactivando firmante de constancias. firmanteId={}, tenantId={}", firmanteId, tenantId);
        ConstanciaFirmanteEntity entity = firmanteRepository.findByTenantIdAndId(tenantId, firmanteId)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CNA_FIRMANTE_NOT_FOUND));

        String oldFirmaUrl = entity.getFirmaImagenUrl();
        entity.setActivo(false);
        entity.setEsPredeterminado(false);
        entity.setFirmaImagenUrl(null);
        entity.setUpdatedBy(usuarioId);
        firmanteRepository.saveAndFlush(entity);

        if (oldFirmaUrl != null) {
            programarLimpiezaStoragePostCommit(oldFirmaUrl, tenantId, usuarioId, clientIp);
        }
        log.info("Paso 2/2 - Firmante desactivado exitosamente. firmanteId={}", firmanteId);
    }

    // ========================================================================
    // SOLICITUD, APROBACIÓN, CANCELACIÓN Y PDF CON CONTROLES ANTI-ADEUDO/VIGENCIA
    // ========================================================================

    @Override
    @Transactional
    public ConstanciaNoAdeudoResponseDTO solicitarConstancia(
            ConstanciaSolicitudRequestDTO dto,
            String tenantId,
            UUID usuarioId,
            boolean esAdmin) {
        log.debug("Paso 1/4 - Validando vivienda, pertenencia y adeudo en vivo. casaId={}, tenantId={}, esAdmin={}",
                dto.getCasaId(), tenantId, esAdmin);

        CasaEntity casa = casaRepository.findByTenantIdAndId(tenantId, dto.getCasaId())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CASA_NOT_FOUND));

        if (casa.getEstatus() != EstatusCasa.ACTIVA || Boolean.TRUE.equals(casa.getEsAreaComun())) {
            throw new CondominioException(CondominioErrorCode.ERR_CASA_INACTIVA,
                    "No se pueden solicitar constancias para unidades inactivas o áreas comunes.");
        }

        validarPertenenciaCasaSiNoAdmin(tenantId, usuarioId, casa.getId(), esAdmin,
                "solicitar constancia de no adeudo para casa " + casa.getId());

        BigDecimal adeudoActual = obtenerAdeudoActivoCasa(tenantId, casa);
        if (adeudoActual.compareTo(BigDecimal.ZERO) > 0) {
            log.warn("Bloqueo de solicitud de constancia por adeudo pendiente. casaId={}, adeudo={}",
                    casa.getId(), adeudoActual);
            throw new CondominioException(CondominioErrorCode.ERR_CNA_CON_ADEUDO,
                    String.format("La vivienda %s registra un adeudo pendiente de $%s MXN. Liquida tus cargos antes de solicitar la constancia.",
                            casa.getNumeroIdentificador(), adeudoActual));
        }

        LocalDate hoy = LocalDate.now(ZONA_HORARIA_CONDOMINIO);
        boolean existeEnProceso = constanciaRepository.existsByTenantIdAndCasaIdAndEstatusIn(
                tenantId, casa.getId(), ESTATUS_EN_PROCESO);
        boolean existeEmitidaVigente = constanciaRepository.existsByTenantIdAndCasaIdAndEstatusAndFechaCorteGreaterThanEqual(
                tenantId, casa.getId(), EstatusConstanciaNoAdeudo.EMITIDA, hoy);
        if (existeEnProceso || existeEmitidaVigente) {
            throw new CondominioException(CondominioErrorCode.ERR_CNA_SOLICITUD_ACTIVA);
        }

        log.debug("Paso 2/4 - Obteniendo costo de expedición vigente.");
        ConstanciaConfigDTO config = obtenerConfiguracion(tenantId);
        BigDecimal costo = config.getCostoExpedicion() != null ? config.getCostoExpedicion() : BigDecimal.ZERO;

        log.debug("Paso 3/4 - Persistiendo solicitud de constancia de no adeudo. costo={}", costo);
        ConstanciaNoAdeudoEntity entity = ConstanciaNoAdeudoEntity.builder()
                .tenantId(tenantId)
                .casa(casa)
                .usuarioSolicitanteId(usuarioId)
                .nombrePropietario(trimToNull(dto.getNombrePropietarioSugerido()))
                .motivoSolicitud(trimToNull(dto.getMotivoSolicitud()))
                .estatus(EstatusConstanciaNoAdeudo.PENDIENTE_APROBACION)
                .costoExpedicion(costo)
                .createdBy(usuarioId)
                .build();

        ConstanciaNoAdeudoEntity saved = constanciaRepository.save(entity);
        log.info("Paso 4/4 - Solicitud de constancia registrada exitosamente. id={}, casa={}",
                saved.getId(), casa.getNumeroIdentificador());

        notificarNuevaSolicitud(saved, tenantId);
        return toResponseDTO(saved, adeudoActual, usuarioId, esAdmin, hoy);
    }

    @Override
    @Transactional
    public ConstanciaNoAdeudoResponseDTO resolverConstancia(
            UUID id,
            ConstanciaResolucionDTO dto,
            String tenantId,
            UUID adminId) {
        log.debug("Paso 1/4 - Buscando solicitud de constancia para resolver. id={}, tenantId={}", id, tenantId);
        ConstanciaNoAdeudoEntity entity = constanciaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CNA_NOT_FOUND));

        if (entity.getEstatus() != EstatusConstanciaNoAdeudo.PENDIENTE_APROBACION) {
            throw new CondominioException(CondominioErrorCode.ERR_CNA_ESTATUS_INVALIDO,
                    "La solicitud ya fue resuelta o cancelada previamente (estatus actual: " + entity.getEstatus() + ").");
        }

        LocalDate hoy = LocalDate.now(ZONA_HORARIA_CONDOMINIO);
        boolean aprobado = Boolean.TRUE.equals(dto.getAprobado());
        CasaEntity casa = entity.getCasa();
        BigDecimal adeudoActual = obtenerAdeudoActivoCasa(tenantId, casa);

        if (aprobado) {
            log.debug("Paso 2/4 - Re-validando adeudo $0.00, propietario y firmante autorizado.");
            if (adeudoActual.compareTo(BigDecimal.ZERO) > 0) {
                throw new CondominioException(CondominioErrorCode.ERR_CNA_CON_ADEUDO,
                        String.format("No es posible aprobar: la vivienda %s ahora registra un adeudo de $%s MXN.",
                                casa.getNumeroIdentificador(), adeudoActual));
            }

            String nombrePropietario = trimToNull(dto.getNombrePropietario()) != null
                    ? dto.getNombrePropietario().trim()
                    : entity.getNombrePropietario();
            if (nombrePropietario == null) {
                throw new CondominioException(CondominioErrorCode.ERR_CASA_DATOS_INVALIDOS,
                        "El nombre legal del propietario es obligatorio para emitir la constancia.");
            }

            ConstanciaFirmanteEntity firmante = resolverFirmanteAutorizado(tenantId, dto.getFirmanteId());
            LocalDate fechaCorte = dto.getFechaCorte() != null
                    ? dto.getFechaCorte()
                    : hoy.withDayOfMonth(hoy.lengthOfMonth());
            if (fechaCorte.isBefore(hoy)) {
                throw new CondominioException(CondominioErrorCode.ERR_CASA_DATOS_INVALIDOS,
                        "La fecha de corte no puede ser anterior al día de hoy.");
            }

            entity.setNombrePropietario(nombrePropietario);
            entity.setFirmante(firmante);
            entity.setFirmanteNombreSnapshot(firmante.getNombreCompleto());
            entity.setFirmanteCargoSnapshot(firmante.getCargo());
            entity.setFirmaImagenUrlSnapshot(firmante.getFirmaImagenUrl());
            entity.setFechaEmision(hoy);
            entity.setFechaCorte(fechaCorte);
            entity.setAprobadoPorUsuarioId(adminId);
            entity.setFechaAprobacion(OffsetDateTime.now());

            BigDecimal costo = entity.getCostoExpedicion() != null ? entity.getCostoExpedicion() : BigDecimal.ZERO;
            if (costo.compareTo(BigDecimal.ZERO) > 0) {
                log.debug("Paso 3/4 - Generando cargo automático CONSTANCIA_NO_ADEUDO por ${}", costo);
                CargoCasaRequestDTO cargoDto = new CargoCasaRequestDTO(
                        casa.getId(),
                        TipoCargo.CONSTANCIA_NO_ADEUDO,
                        entity.getId(),
                        "Constancia de No Adeudo - " + casa.getNumeroIdentificador(),
                        hoy.getYear(),
                        hoy.getMonthValue(),
                        costo,
                        BigDecimal.ZERO,
                        hoy,
                        fechaCorte
                );
                CargoCasaResponseDTO cargoCreado = cargoCasaService.emitirCargoIndividual(cargoDto, tenantId, adminId);
                entity.setCargoCasaId(cargoCreado.id());

                if (cargoCreado.estatus() == EstatusCargo.PAGADO) {
                    emitirSnapshotDefinitivo(entity, configRepository.findByTenantId(tenantId).orElse(null),
                            constanciaRepository);
                    adeudoActual = obtenerAdeudoActivoCasa(tenantId, casa);
                } else {
                    entity.setEstatus(EstatusConstanciaNoAdeudo.APROBADA_PENDIENTE_PAGO);
                    adeudoActual = costo;
                }
            } else {
                log.debug("Paso 3/4 - Emitiendo constancia gratuita con folio y snapshot inmutable.");
                emitirSnapshotDefinitivo(entity, configRepository.findByTenantId(tenantId).orElse(null),
                        constanciaRepository);
            }
        } else {
            log.debug("Paso 2/4 - Rechazando solicitud de constancia.");
            entity.setEstatus(EstatusConstanciaNoAdeudo.RECHAZADA);
            entity.setAprobadoPorUsuarioId(adminId);
            entity.setFechaAprobacion(OffsetDateTime.now());
            entity.setMotivoRechazoCancelacion(trimToNull(dto.getMotivoRechazo()));
        }

        entity.setUpdatedBy(adminId);
        ConstanciaNoAdeudoEntity saved = constanciaRepository.save(entity);
        log.info("Paso 4/4 - Resolución de constancia completada. id={}, estatus={}", saved.getId(), saved.getEstatus());

        notificarResolucion(saved, tenantId);
        return toResponseDTO(saved, adeudoActual, adminId, true, hoy);
    }

    @Override
    @Transactional
    public ConstanciaNoAdeudoResponseDTO cancelarConstancia(
            UUID id,
            String motivo,
            String tenantId,
            UUID usuarioId,
            boolean esAdmin) {
        log.debug("Paso 1/4 - Validando cancelación de constancia. id={}, usuarioId={}, esAdmin={}", id, usuarioId, esAdmin);
        ConstanciaNoAdeudoEntity entity = constanciaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CNA_NOT_FOUND));

        if (!esAdmin && !Objects.equals(entity.getUsuarioSolicitanteId(), usuarioId)) {
            log.warn("Bloqueo anti-IDOR en Constancias: usuario {} intentó cancelar constancia ajena {}", usuarioId, id);
            throw new CondominioException(CondominioErrorCode.ERR_CNA_NO_AUTORIZADO);
        }

        EstatusConstanciaNoAdeudo actual = entity.getEstatus();
        if (actual == EstatusConstanciaNoAdeudo.CANCELADA || actual == EstatusConstanciaNoAdeudo.RECHAZADA) {
            throw new CondominioException(CondominioErrorCode.ERR_CNA_ESTATUS_INVALIDO);
        }
        if (!esAdmin && actual != EstatusConstanciaNoAdeudo.PENDIENTE_APROBACION) {
            throw new CondominioException(CondominioErrorCode.ERR_CNA_ESTATUS_INVALIDO,
                    "Solo un administrador puede cancelar una constancia ya aprobada o emitida.");
        }

        String motivoLimpio = trimToNull(motivo);
        entity.setEstatus(EstatusConstanciaNoAdeudo.CANCELADA);
        entity.setMotivoRechazoCancelacion(motivoLimpio);
        entity.setUpdatedBy(usuarioId);
        ConstanciaNoAdeudoEntity saved = constanciaRepository.save(entity);

        if (saved.getCargoCasaId() != null) {
            String motivoCargo = motivoLimpio != null
                    ? "Cancelación de constancia de no adeudo: " + motivoLimpio
                    : "Cancelación de constancia de no adeudo";
            cargoCasaService.cancelarCargo(saved.getCargoCasaId(), tenantId, usuarioId, motivoCargo);
        }

        notificarCancelacion(saved, motivoLimpio, tenantId, usuarioId);
        LocalDate hoy = LocalDate.now(ZONA_HORARIA_CONDOMINIO);
        BigDecimal adeudo = obtenerAdeudoActivoCasa(tenantId, saved.getCasa());
        log.info("Paso 4/4 - Constancia cancelada exitosamente. id={}", saved.getId());
        return toResponseDTO(saved, adeudo, usuarioId, esAdmin, hoy);
    }

    @Override
    @Transactional(readOnly = true)
    public ConstanciaNoAdeudoResponseDTO obtenerConstanciaPorId(
            UUID id,
            String tenantId,
            UUID usuarioId,
            boolean esAdminLectura,
            boolean esAdminCancelacion) {
        log.debug("Paso 1/2 - Consultando constancia por ID. id={}, tenantId={}, esAdminLectura={}, esAdminCancelacion={}",
                id, tenantId, esAdminLectura, esAdminCancelacion);
        ConstanciaNoAdeudoEntity entity = constanciaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CNA_NOT_FOUND));

        if (!esAdminLectura && !Objects.equals(entity.getUsuarioSolicitanteId(), usuarioId)) {
            UUID casaId = entity.getCasa() != null ? entity.getCasa().getId() : null;
            validarPertenenciaCasaSiNoAdmin(tenantId, usuarioId, casaId, false, "consultar constancia " + id);
        }

        LocalDate hoy = LocalDate.now(ZONA_HORARIA_CONDOMINIO);
        BigDecimal adeudo = obtenerAdeudoActivoCasa(tenantId, entity.getCasa());
        log.debug("Paso 2/2 - Constancia consultada exitosamente. id={}", id);
        return toResponseDTO(entity, adeudo, usuarioId, esAdminCancelacion, hoy);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ConstanciaNoAdeudoResponseDTO> listarConstanciasGlobal(
            String search,
            UUID casaId,
            EstatusConstanciaNoAdeudo estatus,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String tenantId,
            boolean esAdminCancelacion,
            Pageable pageable) {
        log.debug("Consultando bandeja administrativa de constancias. tenantId={}, estatus={}, esAdminCancelacion={}",
                tenantId, estatus, esAdminCancelacion);
        validarRangoFechas(fechaDesde, fechaHasta);
        Specification<ConstanciaNoAdeudoEntity> spec = construirSpec(
                tenantId, casaId, null, null, estatus, fechaDesde, fechaHasta, search);

        Page<ConstanciaNoAdeudoEntity> page = constanciaRepository.findAll(spec, pageable);
        Map<UUID, BigDecimal> adeudos = cargarAdeudosPorCasas(tenantId, page.getContent());
        LocalDate hoy = LocalDate.now(ZONA_HORARIA_CONDOMINIO);
        return page.map(e -> toResponseDTO(e, resolverAdeudoDesdeMapa(e, adeudos), null, esAdminCancelacion, hoy));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ConstanciaNoAdeudoResponseDTO> listarMisConstancias(
            UUID casaId,
            EstatusConstanciaNoAdeudo estatus,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String search,
            boolean soloPropias,
            String tenantId,
            UUID usuarioId,
            boolean esAdmin,
            Pageable pageable) {
        log.debug("Consultando constancias por vivienda del usuario. tenantId={}, casaId={}, soloPropias={}",
                tenantId, casaId, soloPropias);
        validarRangoFechas(fechaDesde, fechaHasta);

        Collection<UUID> casaIdsFiltro;
        if (casaId != null) {
            validarPertenenciaCasaSiNoAdmin(tenantId, usuarioId, casaId, esAdmin, "listar constancias de casa " + casaId);
            casaIdsFiltro = List.of(casaId);
        } else {
            List<UUID> aprobadas = usuarioCasaRepository != null
                    ? usuarioCasaRepository.findCasaIdsAprobadasByTenantIdAndUsuarioId(tenantId, usuarioId, ESTATUS_APROBADOS)
                    : List.of();
            if (aprobadas == null || aprobadas.isEmpty()) {
                return Page.empty(pageable);
            }
            casaIdsFiltro = aprobadas;
        }

        UUID solicitanteFiltro = soloPropias ? usuarioId : null;
        Specification<ConstanciaNoAdeudoEntity> spec = construirSpec(
                tenantId, null, casaIdsFiltro, solicitanteFiltro, estatus, fechaDesde, fechaHasta, search);

        Page<ConstanciaNoAdeudoEntity> page = constanciaRepository.findAll(spec, pageable);
        Map<UUID, BigDecimal> adeudos = cargarAdeudosPorCasas(tenantId, page.getContent());
        LocalDate hoy = LocalDate.now(ZONA_HORARIA_CONDOMINIO);
        // En /mis-constancias siempre aplican reglas de residente para puedeCancelar
        return page.map(e -> toResponseDTO(e, resolverAdeudoDesdeMapa(e, adeudos), usuarioId, false, hoy));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] generarPdfConstancia(UUID id, String tenantId, UUID usuarioId, boolean esAdmin) {
        log.debug("Paso 1/4 - Validando seguridad, estatus, vigencia y adeudo en vivo para PDF. constanciaId={}", id);
        ConstanciaNoAdeudoEntity entity = constanciaRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CNA_NOT_FOUND));

        if (!esAdmin) {
            UUID casaId = entity.getCasa() != null ? entity.getCasa().getId() : null;
            validarPertenenciaCasaSiNoAdmin(tenantId, usuarioId, casaId, false, "descargar PDF de constancia " + id);
        }

        if (entity.getEstatus() != EstatusConstanciaNoAdeudo.EMITIDA) {
            throw new CondominioException(CondominioErrorCode.ERR_CNA_ESTATUS_INVALIDO,
                    "La constancia aún no ha sido emitida ni liberada para descarga (estatus actual: " + entity.getEstatus() + ").");
        }

        LocalDate hoy = LocalDate.now(ZONA_HORARIA_CONDOMINIO);
        if (entity.getFechaCorte() != null && hoy.isAfter(entity.getFechaCorte())) {
            log.warn("Bloqueo de descarga de constancia expirada. id={}, fechaCorte={}, hoy={}",
                    id, entity.getFechaCorte(), hoy);
            throw new CondominioException(CondominioErrorCode.ERR_CNA_EXPIRADA);
        }

        BigDecimal adeudoActual = obtenerAdeudoActivoCasa(tenantId, entity.getCasa());
        if (adeudoActual.compareTo(BigDecimal.ZERO) > 0) {
            log.warn("Bloqueo de descarga de constancia por adeudo posterior a la emisión. id={}, adeudo={}",
                    id, adeudoActual);
            throw new CondominioException(CondominioErrorCode.ERR_CNA_CON_ADEUDO,
                    String.format("Descarga bloqueada: la vivienda %s registra actualmente un adeudo de $%s MXN. Liquida el saldo para rehabilitar la descarga.",
                            entity.getCasa().getNumeroIdentificador(), adeudoActual));
        }

        log.debug("Paso 2/4 - Obteniendo branding del condominio y firma escaneada si aplica.");
        ConstanciaConfigDTO config = obtenerConfiguracion(tenantId);
        TenantBrandingDTO branding = tenantBrandingService != null
                ? tenantBrandingService.obtenerBranding(tenantId)
                : TenantBrandingDTO.DEFAULT;

        String condominioNombre = (branding != null && branding.condominioNombre() != null && !branding.condominioNombre().isBlank())
                ? branding.condominioNombre()
                : config.getRazonSocial();
        String condominioInicial = condominioNombre != null && !condominioNombre.isBlank()
                ? condominioNombre.substring(0, 1).toUpperCase(LOCALE_MX)
                : "C";

        String cuerpo = entity.getCuerpoRenderizadoSnapshot() != null
                ? entity.getCuerpoRenderizadoSnapshot()
                : renderizarPlantillaSegura(config.getCuerpoPlantilla(), construirMapaVariables(entity, config));
        List<String> parrafosCuerpo = Arrays.stream(cuerpo.split("\\r?\\n\\s*\\r?\\n"))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .toList();

        String piePagina = entity.getPiePaginaSnapshot() != null
                ? entity.getPiePaginaSnapshot()
                : renderizarPlantillaSegura(config.getPiePagina(), construirMapaVariables(entity, config));

        String firmaBase64 = resolverImagenComoDataUri(entity.getFirmaImagenUrlSnapshot(), tenantId, usuarioId);
        String urlVerificacion = construirUrlVerificacion(config.getUrlBaseVerificacion(), entity.getFolio());
        String qrSvg = QrCodeSvgGenerator.generateSvg(urlVerificacion, 84);

        log.debug("Paso 3/4 - Renderizando PDF constancia_no_adeudo. folio={}", entity.getFolio());
        Map<String, Object> vars = new HashMap<>();
        vars.put("logoBase64", branding != null ? branding.logoBase64() : null);
        vars.put("condominioNombre", condominioNombre);
        vars.put("condominioInicial", condominioInicial);
        vars.put("tituloDocumento", config.getTituloDocumento());
        vars.put("ciudadEstado", config.getCiudadEstado());
        vars.put("folio", entity.getFolio());
        vars.put("fechaEmisionTexto", formatearFechaLarga(entity.getFechaEmision() != null ? entity.getFechaEmision() : hoy));
        vars.put("fechaCorteTexto", formatearFechaLarga(entity.getFechaCorte() != null ? entity.getFechaCorte() : hoy));
        vars.put("parrafosCuerpo", parrafosCuerpo);
        vars.put("firmaBase64", firmaBase64);
        vars.put("firmanteNombre", entity.getFirmanteNombreSnapshot());
        vars.put("firmanteCargo", entity.getFirmanteCargoSnapshot());
        vars.put("piePagina", piePagina);
        vars.put("qrSvg", qrSvg);

        byte[] pdf = pdfGeneratorService.generatePdfFromTemplate("pdf/constancia_no_adeudo", vars);
        log.info("Paso 4/4 - PDF de constancia generado exitosamente. folio={}, bytes={}", entity.getFolio(), pdf.length);
        return pdf;
    }

    @Override
    @Transactional(readOnly = true)
    public ConstanciaVerificacionPublicaDTO verificarPorFolioPublico(String folio) {
        log.debug("Paso 1/2 - Verificación pública QR de constancia. folio={}", folio);
        if (folio == null || folio.isBlank()) {
            throw new CondominioException(CondominioErrorCode.ERR_CNA_NOT_FOUND);
        }
        ConstanciaNoAdeudoEntity entity = constanciaRepository.findByFolio(folio.trim())
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CNA_NOT_FOUND));

        TenantBrandingDTO branding = tenantBrandingService != null
                ? tenantBrandingService.obtenerBranding(entity.getTenantId())
                : TenantBrandingDTO.DEFAULT;
        String condominioNombre = branding != null ? branding.condominioNombre() : "Condominio Residencial";
        String numeroCasa = entity.getCasa() != null ? entity.getCasa().getNumeroIdentificador() : null;

        LocalDate hoy = LocalDate.now(ZONA_HORARIA_CONDOMINIO);
        BigDecimal adeudoActual = obtenerAdeudoActivoCasa(entity.getTenantId(), entity.getCasa());

        String estatusValidacion;
        boolean valida;
        String mensaje;

        if (entity.getEstatus() == EstatusConstanciaNoAdeudo.CANCELADA) {
            estatusValidacion = "CANCELADA";
            valida = false;
            mensaje = "Esta constancia fue cancelada por la administración y ya no es válida.";
        } else if (entity.getEstatus() == EstatusConstanciaNoAdeudo.RECHAZADA) {
            estatusValidacion = "RECHAZADA";
            valida = false;
            mensaje = "Solicitud rechazada; no constituye una constancia emitida.";
        } else if (entity.getEstatus() != EstatusConstanciaNoAdeudo.EMITIDA) {
            estatusValidacion = "EN_PROCESO";
            valida = false;
            mensaje = "La constancia aún no ha completado su proceso de emisión o pago.";
        } else if (entity.getFechaCorte() != null && hoy.isAfter(entity.getFechaCorte())) {
            estatusValidacion = "EXPIRADA";
            valida = false;
            mensaje = "La constancia superó su fecha de corte (" + entity.getFechaCorte() + ") y perdió vigencia.";
        } else if (adeudoActual.compareTo(BigDecimal.ZERO) > 0) {
            estatusValidacion = "CON_ADEUDO_POSTERIOR";
            valida = false;
            mensaje = "La unidad privativa registra cargos posteriores a la emisión; constancia temporalmente invalidada hasta regularizar saldo.";
        } else {
            estatusValidacion = "VIGENTE";
            valida = true;
            mensaje = "Constancia de No Adeudo auténtica, vigente y con saldo en $0.00 al día de la consulta.";
        }

        log.info("Paso 2/2 - Verificación pública completada. folio={}, estatusValidacion={}, valida={}",
                folio, estatusValidacion, valida);
        return ConstanciaVerificacionPublicaDTO.builder()
                .valida(valida)
                .estatusValidacion(estatusValidacion)
                .folio(entity.getFolio())
                .condominioNombre(condominioNombre)
                .numeroCasa(numeroCasa)
                .fechaEmision(entity.getFechaEmision())
                .fechaCorte(entity.getFechaCorte())
                .firmanteNombre(entity.getFirmanteNombreSnapshot())
                .firmanteCargo(entity.getFirmanteCargoSnapshot())
                .mensaje(mensaje)
                .build();
    }

    // ========================================================================
    // SINCRONIZACIÓN BIDIRECCIONAL CON FINANZAS (PAGO / CANCELACIÓN DE CARGO)
    // ========================================================================

    public static void sincronizarConstanciaPagadaSiAplica(
            ConstanciaNoAdeudoRepository constanciaRepository,
            ConstanciaNoAdeudoConfigRepository configRepository,
            NotificationService notificationService,
            CargoCasaEntity cargo,
            UUID usuarioId) {
        if (constanciaRepository == null || cargo == null
                || cargo.getTipoCargo() != TipoCargo.CONSTANCIA_NO_ADEUDO
                || cargo.getIdReferencia() == null
                || cargo.getEstatus() != EstatusCargo.PAGADO) {
            return;
        }

        constanciaRepository.findByTenantIdAndId(cargo.getTenantId(), cargo.getIdReferencia())
                .ifPresent(constancia -> {
                    if (constancia.getEstatus() != EstatusConstanciaNoAdeudo.APROBADA_PENDIENTE_PAGO) {
                        return;
                    }
                    ConstanciaNoAdeudoConfigEntity config = configRepository != null
                            ? configRepository.findByTenantId(cargo.getTenantId()).orElse(null)
                            : null;
                    emitirSnapshotDefinitivo(constancia, config, constanciaRepository);
                    constancia.setUpdatedBy(usuarioId);
                    ConstanciaNoAdeudoEntity saved = constanciaRepository.save(constancia);
                    log.info("Constancia {} transicionada automáticamente a EMITIDA (folio={}) tras liquidarse cargo {}.",
                            saved.getId(), saved.getFolio(), cargo.getId());
                    notificarConstanciaPagada(notificationService, saved, cargo);
                });
    }

    public static void sincronizarConstanciaCanceladaSiAplica(
            ConstanciaNoAdeudoRepository constanciaRepository,
            NotificationService notificationService,
            CargoCasaEntity cargo,
            UUID usuarioId,
            String motivo) {
        if (constanciaRepository == null || cargo == null
                || cargo.getTipoCargo() != TipoCargo.CONSTANCIA_NO_ADEUDO
                || cargo.getIdReferencia() == null) {
            return;
        }

        constanciaRepository.findByTenantIdAndId(cargo.getTenantId(), cargo.getIdReferencia())
                .ifPresent(constancia -> {
                    if (constancia.getEstatus() == EstatusConstanciaNoAdeudo.CANCELADA
                            || constancia.getEstatus() == EstatusConstanciaNoAdeudo.RECHAZADA) {
                        return;
                    }
                    String motivoLimpio = (motivo != null && !motivo.isBlank())
                            ? motivo.trim()
                            : "Cancelación de cargo asociado en Finanzas";
                    constancia.setEstatus(EstatusConstanciaNoAdeudo.CANCELADA);
                    constancia.setMotivoRechazoCancelacion(motivoLimpio);
                    constancia.setUpdatedBy(usuarioId);
                    ConstanciaNoAdeudoEntity saved = constanciaRepository.save(constancia);
                    log.info("Constancia {} transicionada automáticamente a CANCELADA por anulación de cargo {}.",
                            saved.getId(), cargo.getId());

                    if (saved.getUsuarioSolicitanteId() != null) {
                        String casaNumero = saved.getCasa() != null ? saved.getCasa().getNumeroIdentificador() : "Vivienda";
                        Map<String, Object> metadatos = construirMetadatos(
                                saved, CodigoEventoNotificacion.CONSTANCIA_NO_ADEUDO_CANCELADA,
                                "/constancias/mis-constancias", "Ver Mis Constancias");
                        metadatos.put("motivoCancelacion", motivoLimpio);

                        NotificationRequestDTO notif = NotificationRequestDTO.builder()
                                .titulo("Constancia de No Adeudo cancelada - " + casaNumero)
                                .contenido(String.format("La constancia de %s fue cancelada (%s).", casaNumero, motivoLimpio))
                                .tipo(TipoNotificacion.INFO.name())
                                .canal("WEBSOCKET")
                                .usuarioDestinoId(saved.getUsuarioSolicitanteId().toString())
                                .rolDestino(null)
                                .esBroadcast(false)
                                .metadatos(metadatos)
                                .build();
                        enviarNotificacionSegura(notificationService, cargo.getTenantId(), notif);
                    }
                });
    }

    // ========================================================================
    // HELPERS PRIVADOS
    // ========================================================================

    private static void emitirSnapshotDefinitivo(
            ConstanciaNoAdeudoEntity entity,
            ConstanciaNoAdeudoConfigEntity configEntity,
            ConstanciaNoAdeudoRepository constanciaRepository) {
        LocalDate fechaEmision = entity.getFechaEmision() != null
                ? entity.getFechaEmision()
                : LocalDate.now(ZONA_HORARIA_CONDOMINIO);
        LocalDate fechaCorte = entity.getFechaCorte() != null
                ? entity.getFechaCorte()
                : fechaEmision.withDayOfMonth(fechaEmision.lengthOfMonth());

        entity.setFechaEmision(fechaEmision);
        entity.setFechaCorte(fechaCorte);
        if (entity.getFolio() == null || entity.getFolio().isBlank()) {
            entity.setFolio(generarFolio(entity.getTenantId(), fechaEmision, constanciaRepository));
        }

        ConstanciaConfigDTO configDto = construirConfigSnapshotDto(entity.getTenantId(), configEntity);
        Map<String, String> vars = construirMapaVariables(entity, configDto);
        entity.setCuerpoRenderizadoSnapshot(renderizarPlantillaSegura(configDto.getCuerpoPlantilla(), vars));
        entity.setPiePaginaSnapshot(renderizarPlantillaSegura(configDto.getPiePagina(), vars));
        entity.setEstatus(EstatusConstanciaNoAdeudo.EMITIDA);
    }

    private static String generarFolio(
            String tenantId,
            LocalDate fechaEmision,
            ConstanciaNoAdeudoRepository constanciaRepository) {
        int anio = fechaEmision.getYear();
        long conteoAnio = constanciaRepository.countByTenantIdAndFechaEmisionBetween(
                tenantId,
                LocalDate.of(anio, 1, 1),
                LocalDate.of(anio, 12, 31));
        String sufijoUnico = UUID.randomUUID().toString().substring(0, 4).toUpperCase(Locale.ROOT);
        return String.format("CNA-%d-%04d-%s", anio, conteoAnio + 1, sufijoUnico);
    }

    public static String renderizarPlantillaSegura(String plantilla, Map<String, String> variables) {
        if (plantilla == null) {
            return "";
        }
        String resultado = plantilla;
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            String placeholder = "{{" + entry.getKey() + "}}";
            String valor = entry.getValue() != null ? entry.getValue() : "";
            resultado = resultado.replace(placeholder, valor);
        }
        return resultado;
    }

    private static Map<String, String> construirMapaVariables(
            ConstanciaNoAdeudoEntity entity,
            ConstanciaConfigDTO config) {
        LocalDate fechaEmision = entity.getFechaEmision() != null
                ? entity.getFechaEmision()
                : LocalDate.now(ZONA_HORARIA_CONDOMINIO);
        LocalDate fechaCorte = entity.getFechaCorte() != null
                ? entity.getFechaCorte()
                : fechaEmision.withDayOfMonth(fechaEmision.lengthOfMonth());
        String numeroCasa = entity.getCasa() != null ? entity.getCasa().getNumeroIdentificador() : "Vivienda";

        Map<String, String> vars = new HashMap<>();
        vars.put("razonSocial", nullSafe(config.getRazonSocial(), "CONDOMINIO RESIDENCIAL"));
        vars.put("rfc", nullSafe(config.getRfc(), "N/D"));
        vars.put("domicilioFiscal", nullSafe(config.getDomicilioFiscal(), "Domicilio del Condominio"));
        vars.put("ciudadEstado", nullSafe(config.getCiudadEstado(), "Santiago de Querétaro, Querétaro"));
        vars.put("telefonoContacto", nullSafe(config.getTelefonoContacto(), "N/D"));
        vars.put("correoContacto", nullSafe(config.getCorreoContacto(), "N/D"));
        vars.put("nombrePropietario", nullSafe(entity.getNombrePropietario(), "PROPIETARIO"));
        vars.put("numeroCasa", numeroCasa);
        vars.put("fechaEmision", formatearFechaLarga(fechaEmision));
        vars.put("fechaCorte", formatearFechaLarga(fechaCorte));
        vars.put("anioActual", String.valueOf(fechaEmision.getYear()));
        vars.put("folio", nullSafe(entity.getFolio(), "PENDIENTE"));
        vars.put("nombreFirmante", nullSafe(entity.getFirmanteNombreSnapshot(), "Mesa Directiva"));
        vars.put("cargoFirmante", nullSafe(entity.getFirmanteCargoSnapshot(), "Presidente de la Mesa Directiva"));
        return vars;
    }

    private static ConstanciaConfigDTO construirConfigSnapshotDto(String tenantId, ConstanciaNoAdeudoConfigEntity entity) {
        if (entity != null) {
            return ConstanciaConfigDTO.builder()
                    .id(entity.getId())
                    .razonSocial(entity.getRazonSocial())
                    .rfc(entity.getRfc())
                    .domicilioFiscal(entity.getDomicilioFiscal())
                    .ciudadEstado(entity.getCiudadEstado())
                    .telefonoContacto(entity.getTelefonoContacto())
                    .correoContacto(entity.getCorreoContacto())
                    .tituloDocumento(entity.getTituloDocumento())
                    .cuerpoPlantilla(entity.getCuerpoPlantilla())
                    .piePagina(entity.getPiePagina())
                    .costoExpedicion(entity.getCostoExpedicion())
                    .urlBaseVerificacion(entity.getUrlBaseVerificacion())
                    .placeholdersDisponibles(PLACEHOLDERS_SOPORTADOS)
                    .updatedAt(entity.getUpdatedAt())
                    .build();
        }
        return ConstanciaConfigDTO.builder()
                .razonSocial("ASOCIACIÓN DE CONDÓMINOS DEL CONDOMINIO RESIDENCIAL")
                .rfc("N/D")
                .domicilioFiscal("Domicilio registrado del condominio (" + tenantId + ")")
                .ciudadEstado("Santiago de Querétaro, Querétaro")
                .tituloDocumento("CONSTANCIA DE NO ADEUDO")
                .cuerpoPlantilla(DEFAULT_CUERPO_PLANTILLA)
                .piePagina(DEFAULT_PIE_PAGINA)
                .costoExpedicion(BigDecimal.ZERO)
                .placeholdersDisponibles(PLACEHOLDERS_SOPORTADOS)
                .build();
    }

    private ConstanciaConfigDTO construirConfigPorDefecto(String tenantId) {
        return construirConfigSnapshotDto(tenantId, null);
    }

    private ConstanciaFirmanteEntity resolverFirmanteAutorizado(String tenantId, UUID firmanteId) {
        if (firmanteId != null) {
            ConstanciaFirmanteEntity f = firmanteRepository.findByTenantIdAndId(tenantId, firmanteId)
                    .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CNA_FIRMANTE_NOT_FOUND));
            if (!Boolean.TRUE.equals(f.getActivo())) {
                throw new CondominioException(CondominioErrorCode.ERR_CNA_FIRMANTE_NOT_FOUND);
            }
            return f;
        }
        return firmanteRepository
                .findByTenantIdAndActivoTrueOrderByEsPredeterminadoDescNombreCompletoAsc(tenantId)
                .stream()
                .findFirst()
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_CNA_FIRMANTE_NOT_FOUND,
                        "No hay firmantes autorizados activos configurados. Registra al menos un miembro de la Mesa Directiva."));
    }

    private BigDecimal obtenerAdeudoActivoCasa(String tenantId, CasaEntity casa) {
        if (casa == null || casa.getId() == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal sumCargos = cargoCasaRepository != null
                ? cargoCasaRepository.sumMontoPendientePorCasa(tenantId, casa.getId(), ESTATUS_CARGO_CON_ADEUDO)
                : null;
        if (sumCargos == null) {
            return casa.getTotalAdeudo() != null ? casa.getTotalAdeudo() : BigDecimal.ZERO;
        }
        return sumCargos;
    }

    private Map<UUID, BigDecimal> cargarAdeudosPorCasas(String tenantId, List<ConstanciaNoAdeudoEntity> lista) {
        if (cargoCasaRepository == null || lista == null || lista.isEmpty()) {
            return Map.of();
        }
        List<UUID> casaIds = lista.stream()
                .map(ConstanciaNoAdeudoEntity::getCasa)
                .filter(Objects::nonNull)
                .map(CasaEntity::getId)
                .distinct()
                .toList();
        if (casaIds.isEmpty()) {
            return Map.of();
        }
        List<Object[]> rows = cargoCasaRepository.calcularTotalAdeudoPorCasas(tenantId, casaIds, ESTATUS_CARGO_CON_ADEUDO);
        if (rows == null || rows.isEmpty()) {
            return Map.of();
        }
        Map<UUID, BigDecimal> mapa = new HashMap<>();
        for (Object[] row : rows) {
            if (row != null && row.length >= 2 && row[0] instanceof UUID cid && row[1] instanceof BigDecimal monto) {
                mapa.put(cid, monto);
            }
        }
        return mapa;
    }

    private BigDecimal resolverAdeudoDesdeMapa(ConstanciaNoAdeudoEntity entity, Map<UUID, BigDecimal> mapa) {
        if (entity.getCasa() == null || entity.getCasa().getId() == null) {
            return BigDecimal.ZERO;
        }
        if (mapa.containsKey(entity.getCasa().getId())) {
            return mapa.get(entity.getCasa().getId());
        }
        return BigDecimal.ZERO;
    }

    private String resolverImagenComoDataUri(String urlOrKey, String tenantId, UUID usuarioId) {
        if (urlOrKey == null || urlOrKey.isBlank() || fileStorageService == null) {
            return null;
        }
        if (urlOrKey.startsWith("data:image/")) {
            return urlOrKey;
        }
        try {
            FileDownloadDTO file = fileStorageService.downloadFileByReference(
                    urlOrKey,
                    tenantId,
                    usuarioId != null ? usuarioId.toString() : "SYSTEM",
                    "127.0.0.1");
            if (file == null || file.content() == null || file.content().length == 0) {
                return null;
            }
            String mime = (file.mimeType() != null && file.mimeType().startsWith("image/"))
                    ? file.mimeType()
                    : "image/png";
            return "data:" + mime + ";base64," + Base64.getEncoder().encodeToString(file.content());
        } catch (Exception e) {
            log.warn("No se pudo incrustar imagen de firma desde Storage ({}): {}", urlOrKey, e.getMessage());
            return null;
        }
    }

    private String construirUrlVerificacion(String urlBase, String folio) {
        if (folio == null || folio.isBlank()) {
            return "";
        }
        if (urlBase == null || urlBase.isBlank()) {
            return "/api/v1/condominio/public/constancias/verificar/" + folio;
        }
        String base = urlBase.endsWith("/") ? urlBase.substring(0, urlBase.length() - 1) : urlBase;
        return base + "/" + folio;
    }

    private static String formatearFechaLarga(LocalDate fecha) {
        return fecha != null ? fecha.format(FECHA_LARGA_MX) : "";
    }

    private void programarLimpiezaStoragePostCommit(
            String archivoUrl,
            String tenantId,
            UUID usuarioId,
            String clientIp) {
        if (archivoUrl == null || archivoUrl.isBlank() || fileStorageService == null) {
            return;
        }
        String ipEfectiva = (clientIp != null && !clientIp.isBlank()) ? clientIp.trim() : "127.0.0.1";
        String userRef = usuarioId != null ? usuarioId.toString() : "SYSTEM";
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        fileStorageService.deleteFileByUrl(archivoUrl, true, tenantId, userRef, ipEfectiva);
                    } catch (Exception e) {
                        log.warn("No se pudo limpiar firma anterior en Storage ({}): {}", archivoUrl, e.getMessage());
                    }
                }
            });
        } else {
            try {
                fileStorageService.deleteFileByUrl(archivoUrl, true, tenantId, userRef, ipEfectiva);
            } catch (Exception e) {
                log.warn("No se pudo limpiar firma anterior en Storage ({}): {}", archivoUrl, e.getMessage());
            }
        }
    }

    // ========================================================================
    // NOTIFICACIONES + WEBSOCKET
    // ========================================================================

    private void notificarNuevaSolicitud(ConstanciaNoAdeudoEntity entity, String tenantId) {
        String casaNumero = entity.getCasa() != null ? entity.getCasa().getNumeroIdentificador() : "Vivienda";
        Map<String, Object> metadatos = construirMetadatos(
                entity, CodigoEventoNotificacion.CONSTANCIA_NO_ADEUDO_SOLICITADA,
                "/constancias/gestion", "Revisar Solicitud");

        NotificationRequestDTO notif = NotificationRequestDTO.builder()
                .titulo("Nueva solicitud de Constancia de No Adeudo - " + casaNumero)
                .contenido(String.format("%s solicitó una Constancia de No Adeudo (saldo $0.00 validado). Revisa la bandeja para autorizar.", casaNumero))
                .tipo(TipoNotificacion.SOLICITUD.name())
                .canal("WEBSOCKET")
                .usuarioDestinoId(null)
                .rolDestino("ADMIN")
                .esBroadcast(false)
                .metadatos(metadatos)
                .build();
        enviarNotificacionSegura(notificationService, tenantId, notif);
    }

    private void notificarResolucion(ConstanciaNoAdeudoEntity entity, String tenantId) {
        if (entity.getUsuarioSolicitanteId() == null) {
            return;
        }
        String casaNumero = entity.getCasa() != null ? entity.getCasa().getNumeroIdentificador() : "Vivienda";

        if (entity.getEstatus() == EstatusConstanciaNoAdeudo.EMITIDA) {
            Map<String, Object> metadatos = construirMetadatos(
                    entity, CodigoEventoNotificacion.CONSTANCIA_NO_ADEUDO_APROBADA,
                    "/constancias/mis-constancias", "Descargar Constancia");
            NotificationRequestDTO notif = NotificationRequestDTO.builder()
                    .titulo("Constancia de No Adeudo emitida - " + casaNumero)
                    .contenido(String.format("Tu Constancia de No Adeudo (%s) fue aprobada con folio %s. Ya puedes descargar el PDF oficial.",
                            casaNumero, entity.getFolio()))
                    .tipo(TipoNotificacion.SUCCESS.name())
                    .canal("WEBSOCKET")
                    .usuarioDestinoId(entity.getUsuarioSolicitanteId().toString())
                    .rolDestino(null)
                    .esBroadcast(false)
                    .metadatos(metadatos)
                    .build();
            enviarNotificacionSegura(notificationService, tenantId, notif);
        } else if (entity.getEstatus() == EstatusConstanciaNoAdeudo.APROBADA_PENDIENTE_PAGO) {
            String accionUrl = entity.getCargoCasaId() != null
                    ? "/cuentas/mi-cuenta?cargoId=" + entity.getCargoCasaId()
                    : "/constancias/mis-constancias";
            Map<String, Object> metadatos = construirMetadatos(
                    entity, CodigoEventoNotificacion.CONSTANCIA_NO_ADEUDO_APROBADA,
                    accionUrl, "Ir a Pagar");
            NotificationRequestDTO notif = NotificationRequestDTO.builder()
                    .titulo("Constancia aprobada (pago pendiente) - " + casaNumero)
                    .contenido(String.format("Tu Constancia de No Adeudo para %s fue aprobada. Realiza el pago de $%s MXN para liberar tu PDF.",
                            casaNumero, entity.getCostoExpedicion()))
                    .tipo(TipoNotificacion.SUCCESS.name())
                    .canal("WEBSOCKET")
                    .usuarioDestinoId(entity.getUsuarioSolicitanteId().toString())
                    .rolDestino(null)
                    .esBroadcast(false)
                    .metadatos(metadatos)
                    .build();
            enviarNotificacionSegura(notificationService, tenantId, notif);
        } else if (entity.getEstatus() == EstatusConstanciaNoAdeudo.RECHAZADA) {
            Map<String, Object> metadatos = construirMetadatos(
                    entity, CodigoEventoNotificacion.CONSTANCIA_NO_ADEUDO_RECHAZADA,
                    "/constancias/mis-constancias", "Ver Mis Constancias");
            if (entity.getMotivoRechazoCancelacion() != null) {
                metadatos.put("motivoRechazo", entity.getMotivoRechazoCancelacion());
            }
            NotificationRequestDTO notif = NotificationRequestDTO.builder()
                    .titulo("Solicitud de Constancia rechazada - " + casaNumero)
                    .contenido(String.format("Tu solicitud de Constancia de No Adeudo para %s fue rechazada. Motivo: %s",
                            casaNumero,
                            entity.getMotivoRechazoCancelacion() != null ? entity.getMotivoRechazoCancelacion() : "No especificado"))
                    .tipo(TipoNotificacion.ERROR.name())
                    .canal("WEBSOCKET")
                    .usuarioDestinoId(entity.getUsuarioSolicitanteId().toString())
                    .rolDestino(null)
                    .esBroadcast(false)
                    .metadatos(metadatos)
                    .build();
            enviarNotificacionSegura(notificationService, tenantId, notif);
        }
    }

    private static void notificarConstanciaPagada(
            NotificationService notificationService,
            ConstanciaNoAdeudoEntity entity,
            CargoCasaEntity cargo) {
        String casaNumero = entity.getCasa() != null ? entity.getCasa().getNumeroIdentificador() : "Vivienda";

        if (entity.getUsuarioSolicitanteId() != null) {
            Map<String, Object> metaRes = construirMetadatos(
                    entity, CodigoEventoNotificacion.CONSTANCIA_NO_ADEUDO_PAGADA,
                    "/constancias/mis-constancias", "Descargar Constancia");
            NotificationRequestDTO notifRes = NotificationRequestDTO.builder()
                    .titulo("Constancia de No Adeudo liberada - " + casaNumero)
                    .contenido(String.format("Tu pago de constancia para %s fue confirmado (folio %s). Ya puedes descargar el PDF.",
                            casaNumero, entity.getFolio()))
                    .tipo(TipoNotificacion.PAYMENT.name())
                    .canal("WEBSOCKET")
                    .usuarioDestinoId(entity.getUsuarioSolicitanteId().toString())
                    .rolDestino(null)
                    .esBroadcast(false)
                    .metadatos(metaRes)
                    .build();
            enviarNotificacionSegura(notificationService, cargo.getTenantId(), notifRes);
        }

        Map<String, Object> metaAdm = construirMetadatos(
                entity, CodigoEventoNotificacion.CONSTANCIA_NO_ADEUDO_PAGADA,
                "/constancias/gestion", "Ver Constancias");
        NotificationRequestDTO notifAdm = NotificationRequestDTO.builder()
                .titulo("Constancia de No Adeudo pagada - " + casaNumero)
                .contenido(String.format("Se liquidó el cobro de constancia de %s y quedó emitida con folio %s.",
                        casaNumero, entity.getFolio()))
                .tipo(TipoNotificacion.PAYMENT.name())
                .canal("WEBSOCKET")
                .usuarioDestinoId(null)
                .rolDestino("ADMIN")
                .esBroadcast(false)
                .metadatos(metaAdm)
                .build();
        enviarNotificacionSegura(notificationService, cargo.getTenantId(), notifAdm);
    }

    private void notificarCancelacion(
            ConstanciaNoAdeudoEntity entity,
            String motivoLimpio,
            String tenantId,
            UUID ejecutorId) {
        boolean canceladaPorSolicitante = entity.getUsuarioSolicitanteId() != null
                && entity.getUsuarioSolicitanteId().equals(ejecutorId);

        if (!canceladaPorSolicitante && entity.getUsuarioSolicitanteId() == null) {
            return;
        }

        String casaNumero = entity.getCasa() != null ? entity.getCasa().getNumeroIdentificador() : "Vivienda";
        String accionUrl = canceladaPorSolicitante ? "/constancias/gestion" : "/constancias/mis-constancias";
        String accionTexto = canceladaPorSolicitante ? "Ver Bandeja" : "Ver Mis Constancias";
        String destinatarioId = canceladaPorSolicitante ? null : entity.getUsuarioSolicitanteId().toString();
        String rolDestino = canceladaPorSolicitante ? "ADMIN" : null;

        Map<String, Object> metadatos = construirMetadatos(
                entity, CodigoEventoNotificacion.CONSTANCIA_NO_ADEUDO_CANCELADA, accionUrl, accionTexto);
        if (motivoLimpio != null) {
            metadatos.put("motivoCancelacion", motivoLimpio);
        }

        String base = canceladaPorSolicitante
                ? String.format("%s canceló su solicitud de Constancia de No Adeudo.", casaNumero)
                : String.format("La administración canceló la Constancia de No Adeudo de %s.", casaNumero);
        String contenido = motivoLimpio != null ? base + " Motivo: " + motivoLimpio : base;

        NotificationRequestDTO notif = NotificationRequestDTO.builder()
                .titulo("Constancia de No Adeudo cancelada - " + casaNumero)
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

    private static Map<String, Object> construirMetadatos(
            ConstanciaNoAdeudoEntity entity,
            CodigoEventoNotificacion codigoEvento,
            String accionUrl,
            String accionTexto) {
        Map<String, Object> metadatos = new HashMap<>();
        metadatos.put("codigoEvento", codigoEvento.name());
        metadatos.put("constanciaId", entity.getId().toString());
        metadatos.put("estatus", entity.getEstatus().name());
        if (entity.getFolio() != null) {
            metadatos.put("folio", entity.getFolio());
        }
        if (entity.getCasa() != null) {
            metadatos.put("casaId", entity.getCasa().getId().toString());
            metadatos.put("casaNumero", entity.getCasa().getNumeroIdentificador());
        }
        if (entity.getCargoCasaId() != null) {
            metadatos.put("cargoCasaId", entity.getCargoCasaId().toString());
        }
        metadatos.put("accionUrl", accionUrl);
        metadatos.put("accionTexto", accionTexto);
        metadatos.put("accionTipo", "NAVIGATE");
        return metadatos;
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
            log.warn("No se pudo despachar notificación de constancia en tenant={}: {}", tenantId, e.getMessage());
        }
    }

    // ========================================================================
    // SPECIFICATIONS Y MAPPERS
    // ========================================================================

    private Specification<ConstanciaNoAdeudoEntity> construirSpec(
            String tenantId,
            UUID casaId,
            Collection<UUID> casaIds,
            UUID solicitanteId,
            EstatusConstanciaNoAdeudo estatus,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String search) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));

            if (casaId != null) {
                predicates.add(cb.equal(root.get("casa").get("id"), casaId));
            } else if (casaIds != null && !casaIds.isEmpty()) {
                predicates.add(root.get("casa").get("id").in(casaIds));
            }
            if (solicitanteId != null) {
                predicates.add(cb.equal(root.get("usuarioSolicitanteId"), solicitanteId));
            }
            if (estatus != null) {
                predicates.add(cb.equal(root.get("estatus"), estatus));
            }
            if (fechaDesde != null) {
                OffsetDateTime inicio = fechaDesde.atStartOfDay(ZONA_HORARIA_CONDOMINIO).toOffsetDateTime();
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), inicio));
            }
            if (fechaHasta != null) {
                OffsetDateTime fin = fechaHasta.plusDays(1).atStartOfDay(ZONA_HORARIA_CONDOMINIO).toOffsetDateTime();
                predicates.add(cb.lessThan(root.get("createdAt"), fin));
            }
            if (search != null && !search.isBlank()) {
                String patron = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(cb.coalesce(root.get("folio"), "")), patron),
                        cb.like(cb.lower(cb.coalesce(root.get("nombrePropietario"), "")), patron),
                        cb.like(cb.lower(root.get("casa").get("numeroIdentificador")), patron)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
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
            throw new CondominioException(CondominioErrorCode.ERR_CNA_NO_AUTORIZADO);
        }
        boolean autorizado = usuarioCasaRepository.existsByTenantIdAndUsuarioIdAndCasaIdAndEstatusAprobacionIn(
                tenantId, usuarioId, casaId, ESTATUS_APROBADOS);
        if (!autorizado) {
            log.warn("Bloqueo anti-IDOR/BOLA en Constancias: usuarioId={} intentó {} en casaId={}, tenant={}",
                    usuarioId, accion, casaId, tenantId);
            throw new CondominioException(CondominioErrorCode.ERR_CNA_NO_AUTORIZADO);
        }
    }

    private void validarRangoFechas(LocalDate fechaDesde, LocalDate fechaHasta) {
        if (fechaDesde != null && fechaHasta != null && fechaDesde.isAfter(fechaHasta)) {
            throw new CondominioException(CondominioErrorCode.ERR_CASA_DATOS_INVALIDOS,
                    "La fechaDesde no puede ser posterior a fechaHasta.");
        }
    }

    private ConstanciaConfigDTO toConfigDTO(ConstanciaNoAdeudoConfigEntity entity) {
        return construirConfigSnapshotDto(entity.getTenantId(), entity);
    }

    private ConstanciaFirmanteDTO toFirmanteDTO(ConstanciaFirmanteEntity entity) {
        return ConstanciaFirmanteDTO.builder()
                .id(entity.getId())
                .nombreCompleto(entity.getNombreCompleto())
                .cargo(entity.getCargo())
                .firmaImagenUrl(entity.getFirmaImagenUrl())
                .esPredeterminado(entity.getEsPredeterminado())
                .activo(entity.getActivo())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private ConstanciaNoAdeudoResponseDTO toResponseDTO(
            ConstanciaNoAdeudoEntity entity,
            BigDecimal adeudoActual,
            UUID usuarioActualId,
            boolean puedeCancelarComoAdmin,
            LocalDate hoy) {
        BigDecimal adeudo = adeudoActual != null ? adeudoActual : BigDecimal.ZERO;
        boolean expiradaPorFecha = entity.getEstatus() == EstatusConstanciaNoAdeudo.EMITIDA
                && entity.getFechaCorte() != null
                && hoy.isAfter(entity.getFechaCorte());
        boolean vigenteFecha = entity.getEstatus() == EstatusConstanciaNoAdeudo.EMITIDA
                && !expiradaPorFecha;
        boolean sinAdeudo = adeudo.compareTo(BigDecimal.ZERO) == 0;

        boolean puedeDescargar = false;
        String codigoEstadoDescarga;
        String motivoBloqueoDescarga = null;

        if (entity.getEstatus() == EstatusConstanciaNoAdeudo.PENDIENTE_APROBACION) {
            codigoEstadoDescarga = "PENDIENTE_APROBACION";
            motivoBloqueoDescarga = "Pendiente de autorización administrativa.";
        } else if (entity.getEstatus() == EstatusConstanciaNoAdeudo.APROBADA_PENDIENTE_PAGO) {
            codigoEstadoDescarga = "PENDIENTE_PAGO";
            motivoBloqueoDescarga = "Pendiente de liquidar el pago por expedición.";
        } else if (entity.getEstatus() == EstatusConstanciaNoAdeudo.RECHAZADA) {
            codigoEstadoDescarga = "RECHAZADA";
            motivoBloqueoDescarga = "Solicitud rechazada.";
        } else if (entity.getEstatus() == EstatusConstanciaNoAdeudo.CANCELADA) {
            codigoEstadoDescarga = "CANCELADA";
            motivoBloqueoDescarga = "Constancia cancelada.";
        } else if (!vigenteFecha) {
            codigoEstadoDescarga = "EXPIRADA";
            motivoBloqueoDescarga = "Constancia vencida (fecha de corte " + entity.getFechaCorte()
                    + "). Inicia una nueva solicitud.";
        } else if (!sinAdeudo) {
            codigoEstadoDescarga = "BLOQUEADA_ADEUDO";
            motivoBloqueoDescarga = String.format(
                    "Vivienda con adeudo actual de $%s MXN. Liquida tus cargos para descargar.", adeudo);
        } else {
            puedeDescargar = true;
            codigoEstadoDescarga = "DISPONIBLE";
        }

        EstatusConstanciaNoAdeudo estatus = entity.getEstatus();
        boolean cancelableEstado = estatus != EstatusConstanciaNoAdeudo.CANCELADA
                && estatus != EstatusConstanciaNoAdeudo.RECHAZADA;
        boolean puedeCancelar = cancelableEstado && (
                puedeCancelarComoAdmin || (estatus == EstatusConstanciaNoAdeudo.PENDIENTE_APROBACION
                        && usuarioActualId != null
                        && usuarioActualId.equals(entity.getUsuarioSolicitanteId()))
        );

        return ConstanciaNoAdeudoResponseDTO.builder()
                .id(entity.getId())
                .casaId(entity.getCasa() != null ? entity.getCasa().getId() : null)
                .numeroCasa(entity.getCasa() != null ? entity.getCasa().getNumeroIdentificador() : null)
                .usuarioSolicitanteId(entity.getUsuarioSolicitanteId())
                .folio(entity.getFolio())
                .nombrePropietario(entity.getNombrePropietario())
                .motivoSolicitud(entity.getMotivoSolicitud())
                .estatus(entity.getEstatus())
                .firmanteId(entity.getFirmante() != null ? entity.getFirmante().getId() : null)
                .firmanteNombre(entity.getFirmanteNombreSnapshot())
                .firmanteCargo(entity.getFirmanteCargoSnapshot())
                .fechaEmision(entity.getFechaEmision())
                .fechaCorte(entity.getFechaCorte())
                .costoExpedicion(entity.getCostoExpedicion())
                .cargoCasaId(entity.getCargoCasaId())
                .aprobadoPorUsuarioId(entity.getAprobadoPorUsuarioId())
                .fechaAprobacion(entity.getFechaAprobacion())
                .motivoRechazoCancelacion(entity.getMotivoRechazoCancelacion())
                .vigente(vigenteFecha && sinAdeudo)
                .expiradaPorFecha(expiradaPorFecha)
                .adeudoActualCasa(adeudo)
                .puedeDescargar(puedeDescargar)
                .codigoEstadoDescarga(codigoEstadoDescarga)
                .motivoBloqueoDescarga(motivoBloqueoDescarga)
                .puedeCancelar(puedeCancelar)
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private static String trimToNull(String val) {
        if (val == null || val.isBlank()) {
            return null;
        }
        return val.trim();
    }

    private static String nullSafe(String val, String fallback) {
        return (val != null && !val.isBlank()) ? val.trim() : fallback;
    }
}
