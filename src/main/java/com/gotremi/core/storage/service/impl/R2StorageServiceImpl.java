package com.gotremi.core.storage.service.impl;

import com.gotremi.core.config.StorageProperties;
import com.gotremi.core.storage.dto.FileDownloadDTO;
import com.gotremi.core.storage.dto.FileResponseDTO;
import com.gotremi.core.storage.dto.FileUploadRequestDTO;
import com.gotremi.core.storage.dto.PresignedUploadRequestDTO;
import com.gotremi.core.storage.dto.PresignedUploadResponseDTO;
import com.gotremi.core.storage.dto.PresignedUrlResponseDTO;
import com.gotremi.core.storage.entity.ArchivoEntity;
import com.gotremi.core.storage.entity.BitacoraAuditoriaEntity;
import com.gotremi.core.storage.exception.FileErrorCode;
import com.gotremi.core.storage.exception.FileStorageException;
import com.gotremi.core.storage.repository.ArchivoRepository;
import com.gotremi.core.storage.repository.BitacoraAuditoriaRepository;
import com.gotremi.core.storage.service.FileStorageService;
import com.gotremi.core.storage.service.FileValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.io.IOException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class R2StorageServiceImpl implements FileStorageService {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;
    private final StorageProperties properties;
    private final ArchivoRepository archivoRepository;
    private final BitacoraAuditoriaRepository bitacoraRepository;
    private final FileValidator fileValidator;

    @Override
    @Transactional
    public FileResponseDTO uploadFile(MultipartFile file, FileUploadRequestDTO requestDTO, String usuarioId, String tenantId, String clientIp) {
        String effectiveTenant = resolveTenant(requestDTO, tenantId);
        String modulo = (requestDTO != null && requestDTO.getModulo() != null && !requestDTO.getModulo().isBlank())
                ? requestDTO.getModulo().trim().toUpperCase()
                : "GENERAL";
        boolean esPublico = (requestDTO != null && requestDTO.getEsPublico() != null) && requestDTO.getEsPublico();

        StorageProperties.CategoryProperties categoryConfig = properties.getCategories() != null
                ? properties.getCategories().get(modulo)
                : null;
        if ((categoryConfig != null && categoryConfig.isForcePrivate()) || "ACREDITACIONES".equalsIgnoreCase(modulo)) {
            if (esPublico) {
                log.debug("Privacidad forzada en servidor para categoría '{}': sobrescribiendo esPublico=true a false.", modulo);
            }
            esPublico = false;
        }

        log.debug("Paso 1/5 - Validando archivo e inspeccionando Magic Bytes. modulo={}, tenant={}", modulo, effectiveTenant);
        FileValidator.ValidationResult validation = fileValidator.validateAndInspect(file, modulo);

        UUID fileId = UUID.randomUUID();
        String storageKey = buildStorageKey(esPublico, effectiveTenant, modulo, fileId, validation.getSanitizedExtension());
        String bucketName = properties.getBucketName();

        log.debug("Paso 2/5 - Subiendo objeto binario a Cloudflare R2. storageKey={}, bucket={}", storageKey, bucketName);
        uploadToR2(storageKey, bucketName, validation.getDetectedMimeType(), file);

        String urlPublica = null;
        if (esPublico && properties.getPublicUrlBase() != null && !properties.getPublicUrlBase().isBlank()) {
            urlPublica = String.format("%s/%s", properties.getPublicUrlBase().replaceAll("/+$", ""), storageKey);
        }

        log.debug("Paso 3/5 - Persistiendo metadatos del archivo en base de datos PostgreSQL (util.archivos).");
        ArchivoEntity entity = ArchivoEntity.builder()
                .id(fileId)
                .tenantId(effectiveTenant)
                .modulo(modulo)
                .nombreOriginal(sanitizeOriginalFilename(file.getOriginalFilename()))
                .storageKey(storageKey)
                .bucketName(bucketName)
                .mimeType(validation.getDetectedMimeType())
                .extension(validation.getSanitizedExtension())
                .tamanioBytes(validation.getSizeBytes())
                .checksumSha256(validation.getChecksumSha256())
                .esPublico(esPublico)
                .urlPublica(urlPublica)
                .eliminado(false)
                .creadoPor(usuarioId)
                .actualizadoPor(usuarioId)
                .build();

        try {
            entity = archivoRepository.save(entity);
        } catch (Exception e) {
            log.error("Error al persistir metadatos en BD. Ejecutando compensación (eliminando objeto huérfano en R2): {}", storageKey, e);
            deleteFromR2Silently(storageKey, bucketName);
            throw new FileStorageException(FileErrorCode.ERR_INTERNAL_SERVER_ERROR, "Error al registrar metadatos del archivo.");
        }

        log.debug("Paso 4/5 - Registrando evento en bitácora de auditoría transversal.");
        registrarAuditoria(effectiveTenant, "FILES", "UPLOAD", fileId.toString(), usuarioId, clientIp,
                String.format("{\"modulo\":\"%s\",\"nombreOriginal\":\"%s\",\"tamanioBytes\":%d}", modulo, entity.getNombreOriginal(), entity.getTamanioBytes()));

        log.info("Paso 5/5 - Archivo subido y registrado exitosamente. id={}, storageKey={}", fileId, storageKey);
        return mapToDTO(entity);
    }

    @Override
    @Transactional
    public PresignedUploadResponseDTO initPresignedUpload(
            PresignedUploadRequestDTO requestDTO,
            String usuarioId,
            String tenantId,
            String clientIp) {
        String effectiveTenant = resolveTenant(null, tenantId);
        String modulo = (requestDTO != null && requestDTO.getModulo() != null && !requestDTO.getModulo().isBlank())
                ? requestDTO.getModulo().trim().toUpperCase()
                : "GENERAL";
        boolean esPublico = requestDTO != null && Boolean.TRUE.equals(requestDTO.getEsPublico());

        StorageProperties.CategoryProperties categoryConfig = properties.getCategories() != null
                ? properties.getCategories().get(modulo)
                : null;
        if ((categoryConfig != null && categoryConfig.isForcePrivate()) || "ACREDITACIONES".equalsIgnoreCase(modulo)) {
            if (esPublico) {
                log.debug("Privacidad forzada en servidor para categoría '{}': sobrescribiendo esPublico=true a false.", modulo);
            }
            esPublico = false;
        }

        FileValidator.PresignMetadataValidation validation = fileValidator.validatePresignMetadata(
                requestDTO.getNombreOriginal(),
                requestDTO.getMimeType(),
                requestDTO.getTamanioBytes(),
                modulo);

        UUID fileId = UUID.randomUUID();
        String storageKey = buildStorageKey(esPublico, effectiveTenant, modulo, fileId, validation.getSanitizedExtension());
        String bucketName = properties.getBucketName();

        int durationMinutes = Math.max(5, Math.min(30, properties.getPresignedUploadDurationMinutes()));
        Duration signatureDuration = Duration.ofMinutes(durationMinutes);
        OffsetDateTime expiresAt = OffsetDateTime.now().plusMinutes(durationMinutes);

        PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(storageKey)
                .contentType(validation.getNormalizedMimeType())
                .contentLength(requestDTO.getTamanioBytes())
                .build();

        PresignedPutObjectRequest presignedRequest;
        try {
            presignedRequest = s3Presigner.presignPutObject(
                    PutObjectPresignRequest.builder()
                            .signatureDuration(signatureDuration)
                            .putObjectRequest(putObjectRequest)
                            .build());
        } catch (S3Exception e) {
            log.error("Error firmando PutObjectRequest en Cloudflare R2 para storageKey={}: {}",
                    storageKey, e.awsErrorDetails() != null ? e.awsErrorDetails().errorMessage() : e.getMessage());
            throw new FileStorageException(FileErrorCode.ERR_STORAGE_COMMUNICATION,
                    "Error al generar URL prefirmada de carga en Cloudflare R2.");
        }

        String urlPublica = null;
        if (esPublico && properties.getPublicUrlBase() != null && !properties.getPublicUrlBase().isBlank()) {
            urlPublica = String.format("%s/%s", properties.getPublicUrlBase().replaceAll("/+$", ""), storageKey);
        }

        ArchivoEntity entity = ArchivoEntity.builder()
                .id(fileId)
                .tenantId(effectiveTenant)
                .modulo(modulo)
                .nombreOriginal(sanitizeOriginalFilename(requestDTO.getNombreOriginal()))
                .storageKey(storageKey)
                .bucketName(bucketName)
                .mimeType(validation.getNormalizedMimeType())
                .extension(validation.getSanitizedExtension())
                .tamanioBytes(requestDTO.getTamanioBytes())
                .esPublico(esPublico)
                .urlPublica(urlPublica)
                .eliminado(false)
                .estatus(ArchivoEntity.ESTATUS_PENDING)
                .uploadExpiresAt(expiresAt)
                .creadoPor(usuarioId)
                .actualizadoPor(usuarioId)
                .build();

        archivoRepository.save(entity);

        registrarAuditoria(effectiveTenant, "FILES", "UPLOAD_PRESIGN", fileId.toString(), usuarioId, clientIp,
                String.format("{\"modulo\":\"%s\",\"nombreOriginal\":\"%s\",\"tamanioBytes\":%d,\"estatus\":\"PENDING\"}",
                        modulo, entity.getNombreOriginal(), entity.getTamanioBytes()));

        log.info("Sesión de carga directa R2 inicializada (PENDING). fileId={}, storageKey={}, expiresAt={}",
                fileId, storageKey, expiresAt);

        return PresignedUploadResponseDTO.builder()
                .fileId(fileId)
                .uploadUrl(presignedRequest.url().toString())
                .storageKey(storageKey)
                .expiresInSeconds(signatureDuration.toSeconds())
                .expiresAt(expiresAt)
                .requiredHeaders(Map.of("Content-Type", validation.getNormalizedMimeType()))
                .build();
    }

    @Override
    @Transactional(noRollbackFor = FileStorageException.class)
    public FileResponseDTO confirmPresignedUpload(UUID fileId, String usuarioId, String tenantId, String clientIp, boolean esAdmin) {
        ArchivoEntity entity = archivoRepository.findById(fileId)
                .filter(a -> !Boolean.TRUE.equals(a.getEliminado()))
                .orElseThrow(() -> new FileStorageException(FileErrorCode.ERR_FILE_NOT_FOUND));

        if (tenantId != null && !tenantId.isBlank() && !Objects.equals(entity.getTenantId(), tenantId)) {
            log.warn("Confirmación denegada: tenant no coincide. archivoTenant={}, requestTenant={}",
                    entity.getTenantId(), tenantId);
            throw new FileStorageException(FileErrorCode.ERR_TENANT_ACCESS_DENIED);
        }

        validarAccesoArchivo(entity, usuarioId, esAdmin, true);

        if (ArchivoEntity.ESTATUS_ACTIVE.equalsIgnoreCase(entity.getEstatus())) {
            return mapToDTO(entity);
        }

        if (!ArchivoEntity.ESTATUS_PENDING.equalsIgnoreCase(entity.getEstatus())) {
            throw new FileStorageException(FileErrorCode.ERR_UPLOAD_NOT_PENDING);
        }

        if (entity.getUploadExpiresAt() != null && OffsetDateTime.now().isAfter(entity.getUploadExpiresAt())) {
            deleteFromR2Silently(entity.getStorageKey(), entity.getBucketName());
            entity.setEliminado(true);
            entity.setActualizadoPor(usuarioId);
            archivoRepository.save(entity);
            throw new FileStorageException(FileErrorCode.ERR_UPLOAD_EXPIRED);
        }

        HeadObjectResponse headResponse;
        try {
            headResponse = s3Client.headObject(HeadObjectRequest.builder()
                    .bucket(entity.getBucketName())
                    .key(entity.getStorageKey())
                    .build());
        } catch (NoSuchKeyException e) {
            throw new FileStorageException(FileErrorCode.ERR_OBJECT_NOT_UPLOADED);
        } catch (S3Exception e) {
            if (e.statusCode() == 404) {
                throw new FileStorageException(FileErrorCode.ERR_OBJECT_NOT_UPLOADED);
            }
            log.error("Error al verificar HeadObject en Cloudflare R2 para storageKey={}: {}",
                    entity.getStorageKey(), e.awsErrorDetails() != null ? e.awsErrorDetails().errorMessage() : e.getMessage());
            throw new FileStorageException(FileErrorCode.ERR_STORAGE_COMMUNICATION,
                    "Error al verificar el archivo en Cloudflare R2.");
        }

        long actualSize = headResponse.contentLength() != null ? headResponse.contentLength() : 0L;
        if (actualSize <= 0) {
            deleteFromR2Silently(entity.getStorageKey(), entity.getBucketName());
            entity.setEliminado(true);
            entity.setActualizadoPor(usuarioId);
            archivoRepository.save(entity);
            throw new FileStorageException(FileErrorCode.ERR_FILE_EMPTY);
        }

        long maxSizeBytes = fileValidator.getMaxSizeBytesForCategory(entity.getModulo());
        if (actualSize > maxSizeBytes) {
            deleteFromR2Silently(entity.getStorageKey(), entity.getBucketName());
            entity.setEliminado(true);
            entity.setActualizadoPor(usuarioId);
            archivoRepository.save(entity);
            throw new FileStorageException(FileErrorCode.ERR_FILE_SIZE_EXCEEDED,
                    String.format("El archivo cargado (%.2f MB) excede el límite permitido para la categoría '%s'.",
                            (double) actualSize / (1024 * 1024), entity.getModulo()));
        }

        byte[] sampleBytes;
        try {
            ResponseBytes<GetObjectResponse> sample = s3Client.getObjectAsBytes(GetObjectRequest.builder()
                    .bucket(entity.getBucketName())
                    .key(entity.getStorageKey())
                    .range("bytes=0-8191")
                    .build());
            sampleBytes = sample.asByteArray();
        } catch (S3Exception e) {
            log.error("Error leyendo cabecera de 8KB desde R2 para storageKey={}: {}",
                    entity.getStorageKey(), e.awsErrorDetails() != null ? e.awsErrorDetails().errorMessage() : e.getMessage());
            throw new FileStorageException(FileErrorCode.ERR_STORAGE_COMMUNICATION,
                    "Error al inspeccionar el archivo cargado en Cloudflare R2.");
        }

        String detectedMime;
        try {
            detectedMime = fileValidator.validateMagicBytesFromSample(sampleBytes, entity.getNombreOriginal(), entity.getModulo());
        } catch (FileStorageException ex) {
            deleteFromR2Silently(entity.getStorageKey(), entity.getBucketName());
            entity.setEliminado(true);
            entity.setActualizadoPor(usuarioId);
            archivoRepository.save(entity);
            throw ex;
        }

        entity.setTamanioBytes(actualSize);
        entity.setMimeType(detectedMime);
        entity.setEstatus(ArchivoEntity.ESTATUS_ACTIVE);
        entity.setUploadExpiresAt(null);
        entity.setActualizadoPor(usuarioId);
        entity = archivoRepository.save(entity);

        registrarAuditoria(entity.getTenantId(), "FILES", "UPLOAD_CONFIRM", fileId.toString(), usuarioId, clientIp,
                String.format("{\"modulo\":\"%s\",\"mimeType\":\"%s\",\"tamanioBytes\":%d,\"estatus\":\"ACTIVE\"}",
                        entity.getModulo(), entity.getMimeType(), entity.getTamanioBytes()));

        log.info("Carga directa R2 confirmada y activada (ACTIVE). fileId={}, mime={}, size={}",
                fileId, detectedMime, actualSize);
        return mapToDTO(entity);
    }

    @Override
    @Transactional
    public int purgeExpiredPendingUploads(int horasTolerancia) {
        int horas = Math.max(1, horasTolerancia);
        OffsetDateTime limiteFecha = OffsetDateTime.now().minusHours(horas);
        List<ArchivoEntity> expirados = archivoRepository.findExpiredPendingFiles(limiteFecha);
        if (expirados.isEmpty()) {
            return 0;
        }

        int purgados = 0;
        for (ArchivoEntity entity : expirados) {
            try {
                deleteFromR2Silently(entity.getStorageKey(), entity.getBucketName());
                entity.setEliminado(true);
                entity.setActualizadoPor("SYSTEM_CLEANUP");
                archivoRepository.save(entity);
                purgados++;
            } catch (Exception e) {
                log.warn("No se pudo depurar archivo PENDING expirado id={}: {}", entity.getId(), e.getMessage());
            }
        }
        log.info("Purga de archivos PENDING expirados finalizada. total={}", purgados);
        return purgados;
    }

    @Override
    @Transactional
    public FileResponseDTO replaceFile(UUID id, MultipartFile file, String usuarioId, String tenantId, String clientIp, boolean esAdmin) {
        log.debug("Paso 1/5 - Buscando archivo existente para reemplazo. id={}, tenant={}", id, tenantId);
        ArchivoEntity entity = findActiveFile(id, tenantId);
        validarAccesoArchivo(entity, usuarioId, esAdmin, true);

        log.debug("Paso 2/5 - Validando nuevo archivo e inspeccionando Magic Bytes para módulo {}", entity.getModulo());
        FileValidator.ValidationResult validation = fileValidator.validateAndInspect(file, entity.getModulo());

        String oldStorageKey = entity.getStorageKey();
        String newStorageKey = buildStorageKey(Boolean.TRUE.equals(entity.getEsPublico()), entity.getTenantId(), entity.getModulo(), id, validation.getSanitizedExtension());

        log.debug("Paso 3/5 - Subiendo nueva versión a Cloudflare R2. newStorageKey={}", newStorageKey);
        uploadToR2(newStorageKey, entity.getBucketName(), validation.getDetectedMimeType(), file);

        // Si la clave cambió por extensión distinta, eliminar la anterior de R2
        if (!newStorageKey.equals(oldStorageKey)) {
            deleteFromR2Silently(oldStorageKey, entity.getBucketName());
        }

        String urlPublica = null;
        if (Boolean.TRUE.equals(entity.getEsPublico()) && properties.getPublicUrlBase() != null && !properties.getPublicUrlBase().isBlank()) {
            urlPublica = String.format("%s/%s", properties.getPublicUrlBase().replaceAll("/+$", ""), newStorageKey);
        }

        log.debug("Paso 4/5 - Actualizando metadatos y auditoría en BD.");
        entity.setNombreOriginal(sanitizeOriginalFilename(file.getOriginalFilename()));
        entity.setStorageKey(newStorageKey);
        entity.setMimeType(validation.getDetectedMimeType());
        entity.setExtension(validation.getSanitizedExtension());
        entity.setTamanioBytes(validation.getSizeBytes());
        entity.setChecksumSha256(validation.getChecksumSha256());
        entity.setUrlPublica(urlPublica);
        entity.setActualizadoPor(usuarioId);
        entity = archivoRepository.save(entity);

        registrarAuditoria(entity.getTenantId(), "FILES", "UPDATE", id.toString(), usuarioId, clientIp,
                String.format("{\"nombreOriginal\":\"%s\",\"tamanioBytes\":%d}", entity.getNombreOriginal(), entity.getTamanioBytes()));

        log.info("Paso 5/5 - Archivo reemplazado y actualizado exitosamente. id={}", id);
        return mapToDTO(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public FileResponseDTO getFileMetadata(UUID id, String tenantId, String usuarioId, boolean esAdmin) {
        log.debug("Consultando metadatos del archivo. id={}, tenant={}", id, tenantId);
        ArchivoEntity entity = findActiveFile(id, tenantId);
        validarAccesoArchivo(entity, usuarioId, esAdmin, false);
        return mapToDTO(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public PresignedUrlResponseDTO generatePresignedDownloadUrl(UUID id, String tenantId, String usuarioId, String clientIp, boolean esAdmin) {
        log.debug("Paso 1/3 - Buscando archivo para generación de Presigned URL. id={}, tenant={}", id, tenantId);
        ArchivoEntity entity = findActiveFile(id, tenantId);
        validarAccesoArchivo(entity, usuarioId, esAdmin, false);

        int durationMinutes = properties.getPresignedUrlDurationMinutes() > 0
                ? properties.getPresignedUrlDurationMinutes()
                : 60;

        log.debug("Paso 2/3 - Generando Presigned URL criptográfica con duración de {} minutos.", durationMinutes);
        GetObjectRequest getObjectRequest = GetObjectRequest.builder()
                .bucket(entity.getBucketName())
                .key(entity.getStorageKey())
                .build();

        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofMinutes(durationMinutes))
                .getObjectRequest(getObjectRequest)
                .build();

        PresignedGetObjectRequest presignedObject = s3Presigner.presignGetObject(presignRequest);
        String presignedUrl = presignedObject.url().toString();
        OffsetDateTime expiraAt = OffsetDateTime.now().plusMinutes(durationMinutes);

        log.debug("Paso 3/3 - Registrando evento de descarga en bitácora.");
        registrarAuditoria(entity.getTenantId(), "FILES", "DOWNLOAD_PRESIGNED", id.toString(), usuarioId, clientIp, null);

        log.info("Presigned URL generada exitosamente para archivo id={}", id);
        return PresignedUrlResponseDTO.builder()
                .archivoId(id)
                .presignedUrl(presignedUrl)
                .expiraEnMinutos(durationMinutes)
                .expiraAt(expiraAt)
                .build();
    }

    @Override
    @Transactional
    public void deleteFile(UUID id, boolean permanent, String tenantId, String usuarioId, String clientIp, boolean esAdmin) {
        log.debug("Paso 1/3 - Buscando archivo para eliminación. id={}, tenant={}, permanent={}", id, tenantId, permanent);
        ArchivoEntity entity = findActiveFile(id, tenantId);
        validarAccesoArchivo(entity, usuarioId, esAdmin, true);

        if (permanent) {
            log.debug("Paso 2/3 - Eliminación física permanente de R2 y BD. storageKey={}", entity.getStorageKey());
            deleteFromR2Silently(entity.getStorageKey(), entity.getBucketName());
            archivoRepository.delete(entity);
        } else {
            log.debug("Paso 2/3 - Eliminación lógica (soft-delete) en BD.");
            entity.setEliminado(true);
            entity.setActualizadoPor(usuarioId);
            archivoRepository.save(entity);
        }

        log.debug("Paso 3/3 - Registrando evento de baja en bitácora.");
        registrarAuditoria(entity.getTenantId(), "FILES", permanent ? "DELETE_PERMANENT" : "DELETE_SOFT",
                id.toString(), usuarioId, clientIp, null);

        log.info("Archivo eliminado correctamente. id={}, permanent={}", id, permanent);
    }

    private static final java.util.regex.Pattern UUID_PATTERN = java.util.regex.Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    @Override
    @Transactional
    public void deleteFileByUrl(String fileUrl, boolean permanent, String tenantId, String usuarioId, String clientIp) {
        if (fileUrl == null || fileUrl.isBlank()) {
            return;
        }
        log.debug("Intentando eliminar archivo en storage por URL o clave: {}", fileUrl);

        java.util.Optional<ArchivoEntity> archivoOpt = resolverArchivoPorReferencia(fileUrl);

        if (archivoOpt.isPresent()) {
            ArchivoEntity entity = archivoOpt.get();
            deleteFile(entity.getId(), permanent, tenantId != null ? tenantId : entity.getTenantId(), usuarioId, clientIp, true);
        } else {
            log.debug("No se encontró entidad de metadatos para la URL {}. Intentando eliminación silenciosa directa en R2 si aplica.", fileUrl);
        }
    }

    /**
     * Control anti-BOLA/IDOR sobre archivos dentro de un mismo tenant:
     * - Administradores pueden leer/modificar cualquier archivo de su tenant.
     * - Archivos públicos admiten lectura de metadatos/presigned-url a usuarios del tenant.
     * - Archivos privados y cualquier modificación/eliminación/confirmación exigen ownership (creadoPor == usuarioId).
     */
    private void validarAccesoArchivo(ArchivoEntity entity, String usuarioId, boolean esAdmin, boolean esModificacion) {
        if (esAdmin) {
            return;
        }
        if (!esModificacion && Boolean.TRUE.equals(entity.getEsPublico())) {
            return;
        }
        if (usuarioId == null || usuarioId.isBlank() || !Objects.equals(entity.getCreadoPor(), usuarioId)) {
            log.warn("Seguridad BOLA/IDOR: Acceso denegado a archivo id={} (esModificacion={}, esPublico={}). creadoPor={}, requestUsuario={}",
                    entity.getId(), esModificacion, entity.getEsPublico(), entity.getCreadoPor(), usuarioId);
            throw new FileStorageException(FileErrorCode.ERR_TENANT_ACCESS_DENIED,
                    "No tiene permisos para acceder o modificar este archivo.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] downloadPublicFile(UUID id) {
        return downloadPublicFileWithMetadata(id).content();
    }

    @Override
    @Transactional(readOnly = true)
    public FileDownloadDTO downloadPublicFileWithMetadata(UUID id) {
        log.debug("Descargando archivo público directamente. id={}", id);
        ArchivoEntity entity = archivoRepository.findActiveById(id)
                .orElseThrow(() -> new FileStorageException(FileErrorCode.ERR_FILE_NOT_FOUND));

        if (!Boolean.TRUE.equals(entity.getEsPublico())) {
            log.warn("Intento de acceso público denegado a archivo privado id={}", id);
            throw new FileStorageException(FileErrorCode.ERR_TENANT_ACCESS_DENIED, "El archivo solicitado no es de acceso público.");
        }

        byte[] bytes = fetchBytesFromR2(entity);
        return new FileDownloadDTO(
                bytes,
                entity.getMimeType(),
                entity.getNombreOriginal(),
                bytes.length
        );
    }

    @Override
    @Transactional
    public FileDownloadDTO downloadFileByReference(String fileReference, String tenantId, String usuarioId, String clientIp) {
        if (fileReference == null || fileReference.isBlank()) {
            throw new FileStorageException(FileErrorCode.ERR_FILE_NOT_FOUND);
        }

        log.debug("Paso 1/3 - Resolviendo archivo privado/protegido por referencia.");
        ArchivoEntity entity = resolverArchivoPorReferencia(fileReference)
                .orElseThrow(() -> new FileStorageException(FileErrorCode.ERR_FILE_NOT_FOUND));

        if (tenantId != null && !tenantId.isBlank() && !Objects.equals(entity.getTenantId(), tenantId)) {
            log.warn("Acceso denegado a archivo de otro tenant. archivoTenant={}, requestTenant={}",
                    entity.getTenantId(), tenantId);
            throw new FileStorageException(FileErrorCode.ERR_TENANT_ACCESS_DENIED);
        }

        log.debug("Paso 2/3 - Descargando objeto binario desde R2. id={}, storageKey={}",
                entity.getId(), entity.getStorageKey());
        byte[] bytes = fetchBytesFromR2(entity);

        log.debug("Paso 3/3 - Registrando auditoría de descarga privada. archivoId={}", entity.getId());
        registrarAuditoria(entity.getTenantId(), "FILES", "DOWNLOAD_PRIVATE",
                entity.getId().toString(), usuarioId, clientIp,
                String.format("{\"modulo\":\"%s\"}", entity.getModulo()));

        return new FileDownloadDTO(
                bytes,
                entity.getMimeType(),
                entity.getNombreOriginal(),
                bytes.length
        );
    }

    private java.util.Optional<ArchivoEntity> resolverArchivoPorReferencia(String fileReference) {
        String cleanRef = fileReference.trim();
        java.util.Optional<ArchivoEntity> archivoOpt = archivoRepository.findByStorageKey(cleanRef);

        if (archivoOpt.isEmpty()) {
            archivoOpt = archivoRepository.findByUrlPublica(cleanRef);
        }

        if (archivoOpt.isEmpty()) {
            java.util.regex.Matcher matcher = UUID_PATTERN.matcher(cleanRef);
            if (matcher.find()) {
                try {
                    UUID uuid = UUID.fromString(matcher.group());
                    archivoOpt = archivoRepository.findActiveById(uuid);
                } catch (IllegalArgumentException ignored) {
                    // ignorar referencia no UUID
                }
            }
        }
        return archivoOpt;
    }

    private byte[] fetchBytesFromR2(ArchivoEntity entity) {
        try {
            GetObjectRequest request = GetObjectRequest.builder()
                    .bucket(entity.getBucketName())
                    .key(entity.getStorageKey())
                    .build();

            ResponseBytes<GetObjectResponse> objectBytes = s3Client.getObjectAsBytes(request);
            return objectBytes.asByteArray();
        } catch (S3Exception e) {
            log.error("Error al obtener objeto desde R2:", e);
            throw new FileStorageException(FileErrorCode.ERR_STORAGE_COMMUNICATION);
        }
    }

    private void uploadToR2(String key, String bucket, String contentType, MultipartFile file) {
        try {
            PutObjectRequest putRequest = PutObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .contentType(contentType)
                    .contentLength(file.getSize())
                    .build();

            s3Client.putObject(putRequest, RequestBody.fromInputStream(file.getInputStream(), file.getSize()));
        } catch (S3Exception e) {
            log.error("Error S3/R2 al subir archivo:", e);
            throw new FileStorageException(FileErrorCode.ERR_STORAGE_COMMUNICATION, "Error de comunicación con Cloudflare R2: " + e.awsErrorDetails().errorMessage());
        } catch (IOException e) {
            log.error("Error I/O al leer stream del archivo:", e);
            throw new FileStorageException(FileErrorCode.ERR_INTERNAL_SERVER_ERROR, "Error al procesar el flujo binario del archivo.");
        }
    }

    private void deleteFromR2Silently(String key, String bucket) {
        try {
            DeleteObjectRequest deleteRequest = DeleteObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .build();
            s3Client.deleteObject(deleteRequest);
        } catch (Exception e) {
            log.warn("No se pudo eliminar el objeto de R2 (clave: {}): {}", key, e.getMessage());
        }
    }

    private ArchivoEntity findActiveFile(UUID id, String tenantId) {
        ArchivoEntity entity = archivoRepository.findActiveById(id)
                .orElseThrow(() -> new FileStorageException(FileErrorCode.ERR_FILE_NOT_FOUND));

        if (tenantId != null && !tenantId.isBlank() && !Objects.equals(entity.getTenantId(), tenantId)) {
            log.warn("Intento de acceso denegado a archivo de otro tenant. archivoTenant={}, requestTenant={}",
                    entity.getTenantId(), tenantId);
            throw new FileStorageException(FileErrorCode.ERR_TENANT_ACCESS_DENIED);
        }

        return entity;
    }

    private String buildStorageKey(boolean esPublico, String tenantId, String modulo, UUID fileId, String extension) {
        String scope = esPublico ? "public" : "private";
        return String.format("%s/tenants/%s/%s/%s.%s", scope, tenantId, modulo, fileId, extension);
    }

    private String sanitizeOriginalFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return "archivo_sin_nombre";
        }
        return filename.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private String resolveTenant(FileUploadRequestDTO requestDTO, String tenantFromAuth) {
        if (tenantFromAuth != null && !tenantFromAuth.isBlank()) {
            return tenantFromAuth.trim();
        }
        return "client-default";
    }

    private void registrarAuditoria(String tenantId, String modulo, String accion, String recursoId, String usuario, String ipOrigen, String detallesJson) {
        try {
            BitacoraAuditoriaEntity auditoria = BitacoraAuditoriaEntity.builder()
                    .tenantId(tenantId != null ? tenantId : "tenant-default")
                    .modulo(modulo)
                    .accion(accion)
                    .recursoId(recursoId)
                    .usuario(usuario != null ? usuario : "SISTEMA")
                    .ipOrigen(ipOrigen)
                    .detallesJson(detallesJson)
                    .build();
            bitacoraRepository.save(auditoria);
        } catch (Exception e) {
            log.warn("No se pudo registrar la entrada de auditoría para el recurso {}: {}", recursoId, e.getMessage());
        }
    }

    private FileResponseDTO mapToDTO(ArchivoEntity entity) {
        return FileResponseDTO.builder()
                .id(entity.getId())
                .tenantId(entity.getTenantId())
                .modulo(entity.getModulo())
                .nombreOriginal(entity.getNombreOriginal())
                .storageKey(entity.getStorageKey())
                .bucketName(entity.getBucketName())
                .mimeType(entity.getMimeType())
                .extension(entity.getExtension())
                .tamanioBytes(entity.getTamanioBytes())
                .checksumSha256(entity.getChecksumSha256())
                .esPublico(entity.getEsPublico())
                .urlPublica(entity.getUrlPublica())
                .creadoPor(entity.getCreadoPor())
                .actualizadoPor(entity.getActualizadoPor())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
