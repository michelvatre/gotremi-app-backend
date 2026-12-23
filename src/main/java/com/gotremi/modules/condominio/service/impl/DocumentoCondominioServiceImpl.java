package com.gotremi.modules.condominio.service.impl;

import com.gotremi.core.notification.dto.NotificationRequestDTO;
import com.gotremi.core.notification.dto.TipoNotificacion;
import com.gotremi.core.notification.service.NotificationService;
import com.gotremi.core.storage.dto.FileDownloadDTO;
import com.gotremi.core.storage.service.FileStorageService;
import com.gotremi.modules.condominio.dto.DocumentoCondominioDTO;
import com.gotremi.modules.condominio.entity.DocumentoCondominioEntity;
import com.gotremi.modules.condominio.enums.CodigoEventoNotificacion;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.DocumentoCondominioRepository;
import com.gotremi.modules.condominio.service.DocumentoCondominioService;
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

import java.net.URI;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentoCondominioServiceImpl implements DocumentoCondominioService {

    private static final ZoneId ZONA_HORARIA_CONDOMINIO = ZoneId.of("America/Mexico_City");

    private final DocumentoCondominioRepository documentoRepository;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;

    @Override
    @Transactional
    public DocumentoCondominioDTO publicarDocumento(DocumentoCondominioDTO dto, String tenantId, UUID usuarioId) {
        return publicarDocumento(dto, tenantId, usuarioId, null);
    }

    @Override
    @Transactional
    public DocumentoCondominioDTO publicarDocumento(
            DocumentoCondominioDTO dto,
            String tenantId,
            UUID usuarioId,
            String clientIp) {
        log.debug("Paso 1/3 - Validando documento oficial para publicación. tenantId={}, titulo={}",
                tenantId, dto.getTitulo());

        String urlValidada = validarYNormalizarArchivoUrl(dto.getArchivoUrl());
        String categoriaNormalizada = dto.getCategoria().trim().toUpperCase(Locale.ROOT);
        boolean esPublico = dto.getEsPublicoResidentes() != null ? dto.getEsPublicoResidentes() : true;

        log.debug("Paso 2/3 - Persistiendo documento oficial en base de datos. categoria={}, esPublico={}",
                categoriaNormalizada, esPublico);
        DocumentoCondominioEntity entity = DocumentoCondominioEntity.builder()
                .tenantId(tenantId)
                .titulo(dto.getTitulo().trim())
                .categoria(categoriaNormalizada)
                .descripcion(dto.getDescripcion() != null ? dto.getDescripcion().trim() : null)
                .archivoUrl(urlValidada)
                .esPublicoResidentes(esPublico)
                .createdBy(usuarioId)
                .build();

        DocumentoCondominioEntity saved = documentoRepository.save(entity);

        if (Boolean.TRUE.equals(dto.getNotificarResidentes()) && Boolean.TRUE.equals(saved.getEsPublicoResidentes())) {
            log.debug("Despachando notificación broadcast de documento oficial publicado. documentoId={}", saved.getId());
            notificarDocumentoPublicado(saved, tenantId);
        }

        log.info("Paso 3/3 - Documento publicado exitosamente. id={}, tenantId={}", saved.getId(), tenantId);
        return toDTO(saved);
    }

    @Override
    @Transactional
    public DocumentoCondominioDTO actualizarDocumento(UUID id, DocumentoCondominioDTO dto, String tenantId, UUID usuarioId) {
        return actualizarDocumento(id, dto, tenantId, usuarioId, null);
    }

    @Override
    @Transactional
    public DocumentoCondominioDTO actualizarDocumento(
            UUID id,
            DocumentoCondominioDTO dto,
            String tenantId,
            UUID usuarioId,
            String clientIp) {
        log.debug("Paso 1/4 - Buscando documento existente para actualización. id={}, tenantId={}", id, tenantId);
        DocumentoCondominioEntity entity = documentoRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_DOCS_NOT_FOUND));

        String oldArchivoUrl = entity.getArchivoUrl();
        String newArchivoUrl = dto.getArchivoUrl() != null && !dto.getArchivoUrl().isBlank()
                ? validarYNormalizarArchivoUrl(dto.getArchivoUrl())
                : oldArchivoUrl;

        log.debug("Paso 2/4 - Aplicando nuevos metadatos al documento id={}", id);
        entity.setTitulo(dto.getTitulo().trim());
        entity.setCategoria(dto.getCategoria().trim().toUpperCase(Locale.ROOT));
        entity.setDescripcion(dto.getDescripcion() != null ? dto.getDescripcion().trim() : null);
        entity.setArchivoUrl(newArchivoUrl);
        if (dto.getEsPublicoResidentes() != null) {
            entity.setEsPublicoResidentes(dto.getEsPublicoResidentes());
        }
        entity.setUpdatedBy(usuarioId);

        log.debug("Paso 3/4 - Persistiendo actualización en base de datos antes de limpiar Storage. id={}", id);
        DocumentoCondominioEntity updated = documentoRepository.saveAndFlush(entity);

        if (!Objects.equals(oldArchivoUrl, newArchivoUrl) && oldArchivoUrl != null && !oldArchivoUrl.isBlank()) {
            log.debug("Programando limpieza post-commit de archivo anterior en Storage. oldUrl={}", oldArchivoUrl);
            programarLimpiezaStoragePostCommit(oldArchivoUrl, tenantId, usuarioId, clientIp);
        }

        if (Boolean.TRUE.equals(dto.getNotificarResidentes()) && Boolean.TRUE.equals(updated.getEsPublicoResidentes())) {
            notificarDocumentoPublicado(updated, tenantId);
        }

        log.info("Paso 4/4 - Documento actualizado exitosamente. id={}, tenantId={}", updated.getId(), tenantId);
        return toDTO(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentoCondominioDTO obtenerDocumentoPorId(UUID id, String tenantId, boolean esAdmin) {
        log.debug("Paso 1/2 - Consultando documento oficial por ID. id={}, tenantId={}, esAdmin={}", id, tenantId, esAdmin);
        DocumentoCondominioEntity entity = documentoRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_DOCS_NOT_FOUND));

        validarVisibilidadDocumento(entity, esAdmin, id, tenantId);

        log.debug("Paso 2/2 - Documento oficial recuperado exitosamente. id={}", id);
        return toDTO(entity);
    }

    @Override
    @Transactional
    public FileDownloadDTO descargarDocumento(UUID id, String tenantId, UUID usuarioId, boolean esAdmin, String clientIp) {
        log.debug("Paso 1/3 - Buscando documento oficial para descarga protegida. id={}, tenantId={}, esAdmin={}",
                id, tenantId, esAdmin);
        DocumentoCondominioEntity entity = documentoRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_DOCS_NOT_FOUND));

        validarVisibilidadDocumento(entity, esAdmin, id, tenantId);

        log.debug("Paso 2/3 - Solicitando binario en FileStorageService. url={}", entity.getArchivoUrl());
        String ipEfectiva = normalizarIp(clientIp);
        String usuarioRef = usuarioId != null ? usuarioId.toString() : "SYSTEM";
        FileDownloadDTO file = fileStorageService.downloadFileByReference(
                entity.getArchivoUrl(), tenantId, usuarioRef, ipEfectiva);

        log.info("Paso 3/3 - Descarga de documento completada. id={}, filename={}, sizeBytes={}",
                id, file.filename(), file.sizeBytes());
        return file;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DocumentoCondominioDTO> listarDocumentos(String tenantId, boolean soloPublicos, Pageable pageable) {
        log.debug("Listando documentos del condominio (modo legado). tenantId={}, soloPublicos={}", tenantId, soloPublicos);
        if (soloPublicos) {
            return documentoRepository.findByTenantIdAndEsPublicoResidentesTrue(tenantId, pageable).map(this::toDTO);
        }
        return documentoRepository.findByTenantId(tenantId, pageable).map(this::toDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DocumentoCondominioDTO> listarDocumentos(
            String search,
            String categoria,
            Boolean esPublicoResidentes,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String tenantId,
            boolean esAdmin,
            Pageable pageable) {
        log.debug("Paso 1/2 - Validando rango de fechas y visibilidad. tenantId={}, esAdmin={}, esPublicoParam={}",
                tenantId, esAdmin, esPublicoResidentes);
        validarRangoFechas(fechaDesde, fechaHasta);

        // Regla de seguridad estricta: un no-admin JAMÁS puede listar documentos privados (esPublicoResidentes=false)
        Boolean visibilidadEfectiva = esAdmin ? esPublicoResidentes : Boolean.TRUE;

        Specification<DocumentoCondominioEntity> spec = construirSpecDocumentos(
                tenantId, search, categoria, visibilidadEfectiva, fechaDesde, fechaHasta);

        log.debug("Paso 2/2 - Ejecutando consulta paginada de documentos. visibilidadEfectiva={}", visibilidadEfectiva);
        return documentoRepository.findAll(spec, pageable).map(this::toDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> listarCategorias(String tenantId, boolean esAdmin) {
        log.debug("Consultando categorías documentales activas. tenantId={}, esAdmin={}", tenantId, esAdmin);
        return documentoRepository.findDistinctCategoriasByTenantId(tenantId, !esAdmin);
    }

    @Override
    @Transactional
    public void eliminarDocumento(UUID id, String tenantId, UUID usuarioId) {
        eliminarDocumento(id, tenantId, usuarioId, null);
    }

    @Override
    @Transactional
    public void eliminarDocumento(UUID id, String tenantId, UUID usuarioId, String clientIp) {
        log.debug("Paso 1/3 - Buscando documento para eliminación. id={}, tenantId={}", id, tenantId);
        DocumentoCondominioEntity entity = documentoRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_DOCS_NOT_FOUND));

        String archivoUrl = entity.getArchivoUrl();

        log.debug("Paso 2/3 - Eliminando registro documental en BD antes de depurar Storage. id={}", id);
        documentoRepository.delete(entity);
        documentoRepository.flush();

        programarLimpiezaStoragePostCommit(archivoUrl, tenantId, usuarioId, clientIp);
        log.info("Paso 3/3 - Documento eliminado exitosamente (limpieza en Storage programada). id={}, tenantId={}", id, tenantId);
    }

    private void validarVisibilidadDocumento(
            DocumentoCondominioEntity entity,
            boolean esAdmin,
            UUID documentoId,
            String tenantId) {
        if (!esAdmin && !Boolean.TRUE.equals(entity.getEsPublicoResidentes())) {
            log.warn("Bloqueo de seguridad en Documentos: residente intentó acceder a documento interno id={}, tenant={}",
                    documentoId, tenantId);
            throw new CondominioException(CondominioErrorCode.ERR_DOCS_NO_AUTORIZADO);
        }
    }

    private String validarYNormalizarArchivoUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new CondominioException(CondominioErrorCode.ERR_DOCS_URL_INVALIDA);
        }
        String trimmed = rawUrl.trim();
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (Character.isWhitespace(c) || Character.isISOControl(c)) {
                throw new CondominioException(CondominioErrorCode.ERR_DOCS_URL_INVALIDA);
            }
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("javascript:")
                || lower.startsWith("data:")
                || lower.startsWith("vbscript:")
                || lower.startsWith("file:")
                || trimmed.contains("..")) {
            throw new CondominioException(CondominioErrorCode.ERR_DOCS_URL_INVALIDA);
        }
        if (lower.startsWith("https://") || lower.startsWith("http://")) {
            try {
                URI uri = URI.create(trimmed);
                if (uri.getHost() == null || uri.getHost().isBlank()) {
                    throw new CondominioException(CondominioErrorCode.ERR_DOCS_URL_INVALIDA);
                }
                return trimmed;
            } catch (IllegalArgumentException ex) {
                throw new CondominioException(CondominioErrorCode.ERR_DOCS_URL_INVALIDA);
            }
        }
        // También se acepta una storageKey interna de R2 sin esquema (ej. tenants/... o private/...)
        if (!trimmed.contains(":") && trimmed.contains("/")) {
            return trimmed;
        }
        throw new CondominioException(CondominioErrorCode.ERR_DOCS_URL_INVALIDA);
    }

    private void programarLimpiezaStoragePostCommit(
            String archivoUrl,
            String tenantId,
            UUID usuarioId,
            String clientIp) {
        if (archivoUrl == null || archivoUrl.isBlank()) {
            return;
        }
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    limpiarArchivoStorage(archivoUrl, tenantId, usuarioId, clientIp);
                }
            });
        } else {
            limpiarArchivoStorage(archivoUrl, tenantId, usuarioId, clientIp);
        }
    }

    private void limpiarArchivoStorage(String archivoUrl, String tenantId, UUID usuarioId, String clientIp) {
        if (archivoUrl == null || archivoUrl.isBlank()) {
            return;
        }
        try {
            fileStorageService.deleteFileByUrl(
                    archivoUrl,
                    true,
                    tenantId,
                    usuarioId != null ? usuarioId.toString() : "SYSTEM",
                    normalizarIp(clientIp));
        } catch (Exception e) {
            log.warn("No se pudo eliminar el archivo del storage ({}): {}", archivoUrl, e.getMessage());
        }
    }

    private void notificarDocumentoPublicado(DocumentoCondominioEntity doc, String tenantId) {
        if (notificationService == null || tenantId == null || tenantId.isBlank()) {
            return;
        }
        try {
            Map<String, Object> metadatos = new HashMap<>();
            metadatos.put("codigoEvento", CodigoEventoNotificacion.DOCUMENTO_OFICIAL_PUBLICADO.name());
            metadatos.put("documentoId", doc.getId().toString());
            metadatos.put("titulo", doc.getTitulo());
            metadatos.put("categoria", doc.getCategoria());
            metadatos.put("accionUrl", "/documentos");
            metadatos.put("accionTexto", "Ver Documentos");
            metadatos.put("accionTipo", "NAVIGATE");

            NotificationRequestDTO notif = NotificationRequestDTO.builder()
                    .titulo("Nuevo documento oficial - " + doc.getTitulo())
                    .contenido(String.format("La administración publicó \"%s\" en la categoría %s.",
                            doc.getTitulo(), doc.getCategoria()))
                    .tipo(TipoNotificacion.INFO.name())
                    .canal("WEBSOCKET")
                    .usuarioDestinoId(null)
                    .rolDestino(null)
                    .esBroadcast(true)
                    .metadatos(metadatos)
                    .build();

            notificationService.sendNotification(notif, tenantId, "SYSTEM");
        } catch (Exception e) {
            log.warn("No se pudo enviar notificación de documento publicado en tenant={}: {}", tenantId, e.getMessage());
        }
    }

    private Specification<DocumentoCondominioEntity> construirSpecDocumentos(
            String tenantId,
            String search,
            String categoria,
            Boolean visibilidad,
            LocalDate fechaDesde,
            LocalDate fechaHasta) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("tenantId"), tenantId));

            if (visibilidad != null) {
                predicates.add(cb.equal(root.get("esPublicoResidentes"), visibilidad));
            }
            if (categoria != null && !categoria.isBlank()) {
                predicates.add(cb.equal(cb.upper(root.get("categoria")), categoria.trim().toUpperCase(Locale.ROOT)));
            }
            if (search != null && !search.isBlank()) {
                String patron = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("titulo")), patron),
                        cb.like(cb.lower(cb.coalesce(root.get("descripcion"), "")), patron)
                ));
            }
            if (fechaDesde != null) {
                OffsetDateTime inicioDia = fechaDesde.atStartOfDay(ZONA_HORARIA_CONDOMINIO).toOffsetDateTime();
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), inicioDia));
            }
            if (fechaHasta != null) {
                OffsetDateTime finDia = fechaHasta.plusDays(1).atStartOfDay(ZONA_HORARIA_CONDOMINIO).toOffsetDateTime();
                predicates.add(cb.lessThan(root.get("createdAt"), finDia));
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

    private static String normalizarIp(String clientIp) {
        return (clientIp != null && !clientIp.isBlank()) ? clientIp.trim() : "127.0.0.1";
    }

    private DocumentoCondominioDTO toDTO(DocumentoCondominioEntity entity) {
        return DocumentoCondominioDTO.builder()
                .id(entity.getId())
                .titulo(entity.getTitulo())
                .categoria(entity.getCategoria())
                .descripcion(entity.getDescripcion())
                .archivoUrl(entity.getArchivoUrl())
                .esPublicoResidentes(entity.getEsPublicoResidentes())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
