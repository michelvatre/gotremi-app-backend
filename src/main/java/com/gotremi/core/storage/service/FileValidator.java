package com.gotremi.core.storage.service;

import com.gotremi.core.config.StorageProperties;
import com.gotremi.core.storage.exception.FileErrorCode;
import com.gotremi.core.storage.exception.FileStorageException;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.tika.Tika;
import org.apache.tika.mime.MimeType;
import org.apache.tika.mime.MimeTypes;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

@Slf4j
@Component
@RequiredArgsConstructor
public class FileValidator {

    private final StorageProperties storageProperties;
    private final Tika tika = new Tika();

    @Getter
    public static class ValidationResult {
        private final String detectedMimeType;
        private final String sanitizedExtension;
        private final String checksumSha256;
        private final long sizeBytes;

        public ValidationResult(String detectedMimeType, String sanitizedExtension, String checksumSha256,
                long sizeBytes) {
            this.detectedMimeType = detectedMimeType;
            this.sanitizedExtension = sanitizedExtension;
            this.checksumSha256 = checksumSha256;
            this.sizeBytes = sizeBytes;
        }
    }

    @Getter
    public static class PresignMetadataValidation {
        private final String normalizedMimeType;
        private final String sanitizedExtension;
        private final long maxSizeBytes;

        public PresignMetadataValidation(String normalizedMimeType, String sanitizedExtension, long maxSizeBytes) {
            this.normalizedMimeType = normalizedMimeType;
            this.sanitizedExtension = sanitizedExtension;
            this.maxSizeBytes = maxSizeBytes;
        }
    }

    public PresignMetadataValidation validatePresignMetadata(
            String originalFilename,
            String declaredMimeType,
            long tamanioBytes,
            String modulo) {
        if (tamanioBytes <= 0) {
            throw new FileStorageException(FileErrorCode.ERR_FILE_EMPTY);
        }

        String categoryKey = (modulo != null && !modulo.isBlank()) ? modulo.trim().toUpperCase(Locale.ROOT) : "GENERAL";
        StorageProperties.CategoryProperties categoryConfig = storageProperties.getCategories().get(categoryKey);
        if (categoryConfig == null) {
            log.warn("La categoría funcional '{}' no está configurada en application.yml.", categoryKey);
            throw new FileStorageException(
                    FileErrorCode.ERR_CATEGORY_NOT_FOUND,
                    "La categoría funcional '" + categoryKey + "' no está configurada en el sistema.");
        }

        long maxSizeBytes = categoryConfig.getMaxSizeMb() * 1024 * 1024;
        if (tamanioBytes > maxSizeBytes) {
            log.warn("El tamaño declarado ({}) supera el límite de {} MB para la categoría {}.",
                    tamanioBytes, categoryConfig.getMaxSizeMb(), categoryKey);
            throw new FileStorageException(
                    FileErrorCode.ERR_FILE_SIZE_EXCEEDED,
                    String.format(
                            "El tamaño del archivo (%.2f MB) supera el límite máximo permitido de %d MB para la categoría '%s'.",
                            (double) tamanioBytes / (1024 * 1024), categoryConfig.getMaxSizeMb(), categoryKey));
        }

        String normalizedMime = normalizeMimeType(declaredMimeType);
        List<String> allowedMimes = categoryConfig.getAllowedMimes();
        if (normalizedMime == null || allowedMimes == null || allowedMimes.isEmpty()
                || allowedMimes.stream().noneMatch(m -> m.equalsIgnoreCase(normalizedMime))) {
            log.warn("MIME declarado '{}' no permitido en categoría '{}'. Permitidos={}",
                    declaredMimeType, categoryKey, allowedMimes);
            throw new FileStorageException(
                    FileErrorCode.ERR_MAGIC_BYTES_MISMATCH,
                    String.format(
                            "El tipo MIME declarado (%s) no corresponde a un formato permitido para la categoría '%s'.",
                            declaredMimeType, categoryKey));
        }

        String sanitizedExtension = extractExtension(originalFilename, normalizedMime);
        return new PresignMetadataValidation(normalizedMime, sanitizedExtension, maxSizeBytes);
    }

    public String validateMagicBytesFromSample(byte[] headerBytes, String originalFilename, String modulo) {
        if (headerBytes == null || headerBytes.length == 0) {
            throw new FileStorageException(FileErrorCode.ERR_FILE_EMPTY);
        }

        String categoryKey = (modulo != null && !modulo.isBlank()) ? modulo.trim().toUpperCase(Locale.ROOT) : "GENERAL";
        StorageProperties.CategoryProperties categoryConfig = storageProperties.getCategories().get(categoryKey);
        if (categoryConfig == null) {
            throw new FileStorageException(
                    FileErrorCode.ERR_CATEGORY_NOT_FOUND,
                    "La categoría funcional '" + categoryKey + "' no está configurada en el sistema.");
        }

        String detectedMimeType;
        try (InputStream is = new ByteArrayInputStream(headerBytes)) {
            detectedMimeType = tika.detect(is);
            if (("application/x-tika-ooxml".equalsIgnoreCase(detectedMimeType)
                    || "application/x-tika-msoffice".equalsIgnoreCase(detectedMimeType))
                    && originalFilename != null
                    && !originalFilename.isBlank()) {
                try (InputStream refinedIs = new ByteArrayInputStream(headerBytes)) {
                    String refinedMime = tika.detect(refinedIs, originalFilename);
                    if (refinedMime != null && !refinedMime.isBlank()) {
                        detectedMimeType = refinedMime;
                    }
                }
            }
        } catch (IOException e) {
            log.error("Error al inspeccionar cabecera binaria descargada desde R2:", e);
            throw new FileStorageException(FileErrorCode.ERR_INTERNAL_SERVER_ERROR,
                    "Error al inspeccionar la firma binaria del archivo.");
        }

        final String finalDetectedMime = detectedMimeType;
        List<String> allowedMimes = categoryConfig.getAllowedMimes();
        if (finalDetectedMime == null || allowedMimes == null || allowedMimes.isEmpty()
                || allowedMimes.stream().noneMatch(m -> m.equalsIgnoreCase(finalDetectedMime))) {
            log.warn("Fallo anti-spoofing Magic Bytes (direct-to-R2): MIME detectado '{}' no permitido en categoría '{}'. Permitidos={}",
                    finalDetectedMime, categoryKey, allowedMimes);
            throw new FileStorageException(
                    FileErrorCode.ERR_MAGIC_BYTES_MISMATCH,
                    String.format(
                            "Fallo de seguridad: La firma binaria real del archivo detectada (%s) no corresponde a un formato permitido para la categoría '%s'.",
                            finalDetectedMime, categoryKey));
        }

        return finalDetectedMime;
    }

    public long getMaxSizeBytesForCategory(String modulo) {
        String categoryKey = (modulo != null && !modulo.isBlank()) ? modulo.trim().toUpperCase(Locale.ROOT) : "GENERAL";
        StorageProperties.CategoryProperties categoryConfig = storageProperties.getCategories().get(categoryKey);
        if (categoryConfig == null) {
            throw new FileStorageException(
                    FileErrorCode.ERR_CATEGORY_NOT_FOUND,
                    "La categoría funcional '" + categoryKey + "' no está configurada en el sistema.");
        }
        return categoryConfig.getMaxSizeMb() * 1024 * 1024;
    }

    private String normalizeMimeType(String declaredMimeType) {
        if (declaredMimeType == null || declaredMimeType.isBlank()) {
            return null;
        }
        String clean = declaredMimeType.trim().toLowerCase(Locale.ROOT);
        int semicolonIdx = clean.indexOf(';');
        if (semicolonIdx > 0) {
            clean = clean.substring(0, semicolonIdx).trim();
        }
        return clean.isBlank() ? null : clean;
    }

    public ValidationResult validateAndInspect(MultipartFile file, String modulo) {
        log.debug("Iniciando validación e inspección binaria profunda del archivo. modulo={}, originalFilename={}",
                modulo, file.getOriginalFilename());

        // 1. Validar si el archivo viene vacío
        if (file.isEmpty() || file.getSize() == 0) {
            log.warn("El archivo enviado se encuentra vacío.");
            throw new FileStorageException(FileErrorCode.ERR_FILE_EMPTY);
        }

        // 2. Normalizar y validar existencia de la categoría
        String categoryKey = (modulo != null && !modulo.isBlank()) ? modulo.trim().toUpperCase() : "GENERAL";
        StorageProperties.CategoryProperties categoryConfig = storageProperties.getCategories().get(categoryKey);

        if (categoryConfig == null) {
            log.warn("La categoría funcional '{}' no está configurada en application.yml.", categoryKey);
            throw new FileStorageException(
                    FileErrorCode.ERR_CATEGORY_NOT_FOUND,
                    "La categoría funcional '" + categoryKey + "' no está configurada en el sistema.");
        }

        // 3. Validar límite de peso por categoría
        long maxSizeBytes = categoryConfig.getMaxSizeMb() * 1024 * 1024;
        if (file.getSize() > maxSizeBytes) {
            log.warn("El archivo ({}) supera el límite de {} MB para la categoría {}.",
                    file.getSize(), categoryConfig.getMaxSizeMb(), categoryKey);
            throw new FileStorageException(
                    FileErrorCode.ERR_FILE_SIZE_EXCEEDED,
                    String.format(
                            "El tamaño del archivo (%.2f MB) supera el límite máximo permitido de %d MB para la categoría '%s'.",
                            (double) file.getSize() / (1024 * 1024), categoryConfig.getMaxSizeMb(), categoryKey));
        }

        // 4. Inspección profunda de Magic Bytes (Firma Binaria Real con Apache Tika)
        String detectedMimeType;
        try (InputStream is = new BufferedInputStream(file.getInputStream())) {
            detectedMimeType = tika.detect(is);
            // Si la firma binaria pura corresponde a un contenedor Office Open XML legítimo (application/x-tika-ooxml),
            // refinamos el subtipo específico (.docx, .xlsx, .pptx) sin comprometer la validación de Magic Bytes
            if (("application/x-tika-ooxml".equalsIgnoreCase(detectedMimeType)
                    || "application/x-tika-msoffice".equalsIgnoreCase(detectedMimeType))
                    && file.getOriginalFilename() != null
                    && !file.getOriginalFilename().isBlank()) {
                try (InputStream refinedIs = new BufferedInputStream(file.getInputStream())) {
                    String refinedMime = tika.detect(refinedIs, file.getOriginalFilename());
                    if (refinedMime != null && !refinedMime.isBlank()) {
                        detectedMimeType = refinedMime;
                    }
                }
            }
        } catch (IOException e) {
            log.error("Error al leer stream binario del archivo:", e);
            throw new FileStorageException(FileErrorCode.ERR_INTERNAL_SERVER_ERROR,
                    "Error al inspeccionar la firma binaria del archivo.");
        }

        log.debug("Inspección Magic Bytes completada. MIME Real detectado={}", detectedMimeType);

        // 5. Validar contra lista blanca de la categoría
        List<String> allowedMimes = categoryConfig.getAllowedMimes();
        if (allowedMimes == null || allowedMimes.isEmpty() || !allowedMimes.contains(detectedMimeType.toLowerCase())) {
            log.warn(
                    "Fallo de seguridad Magic Bytes: MIME detectado '{}' no permitido en categoría '{}'. Permitidos={}",
                    detectedMimeType, categoryKey, allowedMimes);
            throw new FileStorageException(
                    FileErrorCode.ERR_MAGIC_BYTES_MISMATCH,
                    String.format(
                            "Fallo de seguridad: La firma binaria real del archivo detectada (%s) no corresponde a un formato permitido para la categoría '%s'.",
                            detectedMimeType, categoryKey));
        }

        // 6. Extracción y normalización de extensión
        String sanitizedExtension = extractExtension(file.getOriginalFilename(), detectedMimeType);

        // 7. Cálculo de Checksum SHA-256 para integridad
        String checksumSha256 = calculateSha256(file);

        return new ValidationResult(detectedMimeType, sanitizedExtension, checksumSha256, file.getSize());
    }

    private final MimeTypes mimeRepository = org.apache.tika.mime.MimeTypes.getDefaultMimeTypes();

    private String extractExtension(String originalFilename, String mimeType) {
        if (originalFilename != null && originalFilename.contains(".")) {
            String ext = originalFilename.substring(originalFilename.lastIndexOf('.') + 1).toLowerCase().trim();
            // Sanitizar caracteres no alfanuméricos
            ext = ext.replaceAll("[^a-z0-9]", "");
            if (!ext.isBlank() && ext.length() <= 10) {
                return ext;
            }
        }

        // Resolución dinámica y universal mediante el catálogo oficial IANA de Apache
        // Tika
        try {
            MimeType mt = mimeRepository.forName(mimeType);
            String ext = mt.getExtension();
            if (ext != null && !ext.isBlank()) {
                return ext.replaceFirst("^\\.", "");
            }
        } catch (Exception e) {
            log.warn("No se pudo resolver dinámicamente la extensión para el MIME type '{}': {}", mimeType,
                    e.getMessage());
        }

        return "bin";
    }

    private String calculateSha256(MultipartFile file) {
        try (InputStream is = file.getInputStream()) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = is.read(buffer)) != -1) {
                digest.update(buffer, 0, bytesRead);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException | IOException e) {
            log.warn("No se pudo calcular el checksum SHA-256 del archivo:", e);
            return null;
        }
    }
}
