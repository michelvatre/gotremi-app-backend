package com.gotremi.core.storage.service;

import com.gotremi.core.config.StorageProperties;
import com.gotremi.core.storage.dto.FileResponseDTO;
import com.gotremi.core.storage.dto.FileUploadRequestDTO;
import com.gotremi.core.storage.dto.PresignedUploadRequestDTO;
import com.gotremi.core.storage.dto.PresignedUploadResponseDTO;
import com.gotremi.core.storage.dto.PresignedUrlResponseDTO;
import com.gotremi.core.storage.entity.ArchivoEntity;
import com.gotremi.core.storage.exception.FileErrorCode;
import com.gotremi.core.storage.exception.FileStorageException;
import com.gotremi.core.storage.repository.ArchivoRepository;
import com.gotremi.core.storage.repository.BitacoraAuditoriaRepository;
import com.gotremi.core.storage.service.impl.R2StorageServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class R2StorageServiceTest {

    @Mock
    private S3Client s3Client;

    @Mock
    private S3Presigner s3Presigner;

    @Mock
    private ArchivoRepository archivoRepository;

    @Mock
    private BitacoraAuditoriaRepository bitacoraRepository;

    @Mock
    private FileValidator fileValidator;

    private StorageProperties properties;
    private R2StorageServiceImpl storageService;

    @BeforeEach
    void setUp() {
        properties = new StorageProperties();
        properties.setBucketName("test-bucket");
        properties.setPublicUrlBase("https://pub-test.r2.dev");
        properties.setPresignedUrlDurationMinutes(30);

        storageService = new R2StorageServiceImpl(
                s3Client,
                s3Presigner,
                properties,
                archivoRepository,
                bitacoraRepository,
                fileValidator
        );
    }

    @Test
    @DisplayName("Debe subir un archivo a R2 y registrar metadatos en BD exitosamente")
    void shouldUploadFileSuccessfully() {
        byte[] content = new byte[]{1, 2, 3};
        MockMultipartFile file = new MockMultipartFile("file", "foto.png", "image/png", content);
        FileUploadRequestDTO requestDTO = FileUploadRequestDTO.builder()
                .modulo("IMAGEN")
                .esPublico(true)
                .build();

        FileValidator.ValidationResult validationResult = new FileValidator.ValidationResult(
                "image/png", "png", "sha256-dummy", 3L
        );

        when(fileValidator.validateAndInspect(any(), any())).thenReturn(validationResult);
        when(s3Client.putObject(any(PutObjectRequest.class), any(software.amazon.awssdk.core.sync.RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().build());

        when(archivoRepository.save(any(ArchivoEntity.class))).thenAnswer(invocation -> {
            ArchivoEntity entity = invocation.getArgument(0);
            entity.setCreatedAt(OffsetDateTime.now());
            entity.setUpdatedAt(OffsetDateTime.now());
            return entity;
        });

        FileResponseDTO response = storageService.uploadFile(file, requestDTO, "usr-uuid-1", "tenant-123", "127.0.0.1");

        assertNotNull(response);
        assertEquals("tenant-123", response.getTenantId());
        assertEquals("IMAGEN", response.getModulo());
        assertEquals("image/png", response.getMimeType());
        assertNotNull(response.getUrlPublica());
        verify(archivoRepository).save(any(ArchivoEntity.class));
        verify(bitacoraRepository).save(any());
    }

    @Test
    @DisplayName("Debe generar Presigned URL para descarga temporal de archivo privado")
    void shouldGeneratePresignedDownloadUrl() throws Exception {
        UUID fileId = UUID.randomUUID();
        ArchivoEntity entity = ArchivoEntity.builder()
                .id(fileId)
                .tenantId("tenant-123")
                .modulo("DOCUMENTO")
                .nombreOriginal("contrato.pdf")
                .storageKey("tenants/tenant-123/DOCUMENTO/" + fileId + ".pdf")
                .bucketName("test-bucket")
                .mimeType("application/pdf")
                .extension("pdf")
                .tamanioBytes(1024L)
                .esPublico(false)
                .eliminado(false)
                .creadoPor("usr-1")
                .build();

        when(archivoRepository.findActiveById(fileId)).thenReturn(Optional.of(entity));

        PresignedGetObjectRequest mockPresigned = org.mockito.Mockito.mock(PresignedGetObjectRequest.class);
        when(mockPresigned.url()).thenReturn(URI.create("https://r2.test.com/signed-url").toURL());
        when(s3Presigner.presignGetObject(any(GetObjectPresignRequest.class))).thenReturn(mockPresigned);

        PresignedUrlResponseDTO result = storageService.generatePresignedDownloadUrl(fileId, "tenant-123", "usr-1", "127.0.0.1");

        assertNotNull(result);
        assertEquals(fileId, result.getArchivoId());
        assertEquals("https://r2.test.com/signed-url", result.getPresignedUrl());
        assertEquals(30, result.getExpiraEnMinutos());
    }

    @Test
    @DisplayName("Debe lanzar excepción si el archivo no existe")
    void shouldThrowWhenFileNotFound() {
        UUID nonExistentId = UUID.randomUUID();
        when(archivoRepository.findActiveById(nonExistentId)).thenReturn(Optional.empty());

        FileStorageException ex = assertThrows(FileStorageException.class, () ->
                storageService.getFileMetadata(nonExistentId, "tenant-123"));

        assertEquals(FileErrorCode.ERR_FILE_NOT_FOUND.getCodError(), ex.getCodError());
    }

    @Test
    @DisplayName("Debe rechazar acceso si el tenant no coincide (Aislamiento Multitenant)")
    void shouldRejectWhenTenantMismatch() {
        UUID fileId = UUID.randomUUID();
        ArchivoEntity entity = ArchivoEntity.builder()
                .id(fileId)
                .tenantId("tenant-ORIGINAL")
                .eliminado(false)
                .build();

        when(archivoRepository.findActiveById(fileId)).thenReturn(Optional.of(entity));

        FileStorageException ex = assertThrows(FileStorageException.class, () ->
                storageService.getFileMetadata(fileId, "tenant-HACKER"));

        assertEquals(FileErrorCode.ERR_TENANT_ACCESS_DENIED.getCodError(), ex.getCodError());
    }

    @Test
    @DisplayName("Debe inicializar carga directa Presigned PUT y forzar privacidad en ACREDITACIONES")
    void shouldInitPresignedUploadAndForcePrivateForAcreditaciones() throws Exception {
        PresignedUploadRequestDTO requestDTO = PresignedUploadRequestDTO.builder()
                .nombreOriginal("ine_frente.pdf")
                .mimeType("application/pdf")
                .tamanioBytes(102400L)
                .modulo("ACREDITACIONES")
                .esPublico(true)
                .build();

        when(fileValidator.validatePresignMetadata("ine_frente.pdf", "application/pdf", 102400L, "ACREDITACIONES"))
                .thenReturn(new FileValidator.PresignMetadataValidation("application/pdf", "pdf", 20L * 1024 * 1024));

        PresignedPutObjectRequest mockPresigned = mock(PresignedPutObjectRequest.class);
        when(mockPresigned.url()).thenReturn(URI.create("https://r2.test.com/presigned-put").toURL());
        when(s3Presigner.presignPutObject(any(PutObjectPresignRequest.class))).thenReturn(mockPresigned);
        when(archivoRepository.save(any(ArchivoEntity.class))).thenAnswer(i -> i.getArgument(0));

        PresignedUploadResponseDTO response = storageService.initPresignedUpload(
                requestDTO, "usr-1", "tenant-123", "127.0.0.1");

        assertNotNull(response.getFileId());
        assertEquals("https://r2.test.com/presigned-put", response.getUploadUrl());
        assertTrue(response.getStorageKey().startsWith("private/tenants/tenant-123/ACREDITACIONES/"));
        assertEquals("application/pdf", response.getRequiredHeaders().get("Content-Type"));
        assertEquals(900L, response.getExpiresInSeconds());
        verify(archivoRepository).save(any(ArchivoEntity.class));
        verify(bitacoraRepository).save(any());
    }

    @Test
    @DisplayName("Debe confirmar carga directa verificando HeadObject y Magic Bytes de los primeros 8KB")
    void shouldConfirmPresignedUploadSuccessfully() {
        UUID fileId = UUID.randomUUID();
        ArchivoEntity pending = ArchivoEntity.builder()
                .id(fileId)
                .tenantId("tenant-123")
                .modulo("EVIDENCIAS_CARGO")
                .nombreOriginal("evidencia.mp4")
                .storageKey("public/tenants/tenant-123/EVIDENCIAS_CARGO/" + fileId + ".mp4")
                .bucketName("test-bucket")
                .mimeType("video/mp4")
                .extension("mp4")
                .tamanioBytes(2048L)
                .esPublico(true)
                .urlPublica("https://pub-test.r2.dev/public/tenants/tenant-123/EVIDENCIAS_CARGO/" + fileId + ".mp4")
                .estatus(ArchivoEntity.ESTATUS_PENDING)
                .uploadExpiresAt(OffsetDateTime.now().plusMinutes(10))
                .eliminado(false)
                .creadoPor("usr-1")
                .build();

        when(archivoRepository.findById(fileId)).thenReturn(Optional.of(pending));
        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().contentLength(2048L).build());
        when(fileValidator.getMaxSizeBytesForCategory("EVIDENCIAS_CARGO")).thenReturn(250L * 1024 * 1024);
        when(s3Client.getObjectAsBytes(any(GetObjectRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), new byte[]{0, 0, 0, 24, 102, 116, 121, 112}));
        when(fileValidator.validateMagicBytesFromSample(any(), eq("evidencia.mp4"), eq("EVIDENCIAS_CARGO")))
                .thenReturn("video/mp4");
        when(archivoRepository.save(any(ArchivoEntity.class))).thenAnswer(i -> i.getArgument(0));

        FileResponseDTO result = storageService.confirmPresignedUpload(fileId, "usr-1", "tenant-123", "127.0.0.1");

        assertEquals(fileId, result.getId());
        assertEquals(ArchivoEntity.ESTATUS_ACTIVE, pending.getEstatus());
        assertNull(pending.getUploadExpiresAt());
        assertEquals("video/mp4", result.getMimeType());
        assertEquals(2048L, result.getTamanioBytes());
    }

    @Test
    @DisplayName("Debe devolver COF-VAL-007 cuando HeadObject indica que el archivo aún no existe en R2")
    void shouldFailConfirmWhenObjectNotYetInR2() {
        UUID fileId = UUID.randomUUID();
        ArchivoEntity pending = ArchivoEntity.builder()
                .id(fileId)
                .tenantId("tenant-123")
                .modulo("EVIDENCIAS_CARGO")
                .storageKey("public/tenants/tenant-123/EVIDENCIAS_CARGO/" + fileId + ".mp4")
                .bucketName("test-bucket")
                .estatus(ArchivoEntity.ESTATUS_PENDING)
                .uploadExpiresAt(OffsetDateTime.now().plusMinutes(10))
                .eliminado(false)
                .creadoPor("usr-1")
                .build();

        when(archivoRepository.findById(fileId)).thenReturn(Optional.of(pending));
        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenThrow(NoSuchKeyException.builder().message("not found").build());

        FileStorageException ex = assertThrows(FileStorageException.class, () ->
                storageService.confirmPresignedUpload(fileId, "usr-1", "tenant-123", "127.0.0.1"));

        assertEquals(FileErrorCode.ERR_OBJECT_NOT_UPLOADED.getCodError(), ex.getCodError());
        assertFalse(pending.getEliminado());
    }

    @Test
    @DisplayName("Debe eliminar en R2 y marcar eliminado=true cuando falla la validación anti-spoofing en confirm")
    void shouldDeleteFromR2WhenMagicBytesFailOnConfirm() {
        UUID fileId = UUID.randomUUID();
        ArchivoEntity pending = ArchivoEntity.builder()
                .id(fileId)
                .tenantId("tenant-123")
                .modulo("EVIDENCIAS_CARGO")
                .nombreOriginal("fake.mp4")
                .storageKey("public/tenants/tenant-123/EVIDENCIAS_CARGO/" + fileId + ".mp4")
                .bucketName("test-bucket")
                .estatus(ArchivoEntity.ESTATUS_PENDING)
                .uploadExpiresAt(OffsetDateTime.now().plusMinutes(10))
                .eliminado(false)
                .creadoPor("usr-1")
                .build();

        when(archivoRepository.findById(fileId)).thenReturn(Optional.of(pending));
        when(s3Client.headObject(any(HeadObjectRequest.class)))
                .thenReturn(HeadObjectResponse.builder().contentLength(512L).build());
        when(fileValidator.getMaxSizeBytesForCategory("EVIDENCIAS_CARGO")).thenReturn(250L * 1024 * 1024);
        when(s3Client.getObjectAsBytes(any(GetObjectRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), new byte[]{35, 33, 47, 98, 105, 110}));
        when(fileValidator.validateMagicBytesFromSample(any(), eq("fake.mp4"), eq("EVIDENCIAS_CARGO")))
                .thenThrow(new FileStorageException(FileErrorCode.ERR_MAGIC_BYTES_MISMATCH));

        FileStorageException ex = assertThrows(FileStorageException.class, () ->
                storageService.confirmPresignedUpload(fileId, "usr-1", "tenant-123", "127.0.0.1"));

        assertEquals(FileErrorCode.ERR_MAGIC_BYTES_MISMATCH.getCodError(), ex.getCodError());
        assertTrue(pending.getEliminado());
        verify(s3Client).deleteObject(any(DeleteObjectRequest.class));
        verify(archivoRepository).save(pending);
    }

    @Test
    @DisplayName("Debe purgar registros PENDING expirados en R2 y marcarlos eliminados en BD")
    void shouldPurgeExpiredPendingUploads() {
        ArchivoEntity expired = ArchivoEntity.builder()
                .id(UUID.randomUUID())
                .tenantId("tenant-123")
                .storageKey("public/tenants/tenant-123/EVIDENCIAS_CARGO/abandoned.mp4")
                .bucketName("test-bucket")
                .estatus(ArchivoEntity.ESTATUS_PENDING)
                .uploadExpiresAt(OffsetDateTime.now().minusHours(3))
                .eliminado(false)
                .build();

        when(archivoRepository.findExpiredPendingFiles(any(OffsetDateTime.class))).thenReturn(List.of(expired));

        int purgados = storageService.purgeExpiredPendingUploads(2);

        assertEquals(1, purgados);
        assertTrue(expired.getEliminado());
        assertEquals("SYSTEM_CLEANUP", expired.getActualizadoPor());
        verify(s3Client).deleteObject(any(DeleteObjectRequest.class));
        verify(archivoRepository).save(expired);
    }

    @Test
    @DisplayName("Debe descargar archivo público con su mimeType y metadatos reales")
    void shouldDownloadPublicFileWithMetadata() {
        UUID fileId = UUID.randomUUID();
        byte[] content = new byte[]{10, 20, 30};
        ArchivoEntity publicFile = ArchivoEntity.builder()
                .id(fileId)
                .tenantId("tenant-123")
                .nombreOriginal("logo.png")
                .mimeType("image/png")
                .storageKey("public/tenants/tenant-123/IMAGEN/logo.png")
                .bucketName("test-bucket")
                .esPublico(true)
                .eliminado(false)
                .build();

        when(archivoRepository.findActiveById(fileId)).thenReturn(Optional.of(publicFile));
        when(s3Client.getObjectAsBytes(any(GetObjectRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), content));

        com.gotremi.core.storage.dto.FileDownloadDTO dto = storageService.downloadPublicFileWithMetadata(fileId);

        assertEquals("image/png", dto.mimeType());
        assertEquals("logo.png", dto.filename());
        assertEquals(3L, dto.sizeBytes());
        assertEquals(3, dto.content().length);
    }

    @Test
    @DisplayName("DIN-02 BOLA/IDOR: usuario no dueño ni admin no puede leer ni modificar archivo privado")
    void shouldDenyNonOwnerOnPrivateFile() {
        UUID fileId = UUID.randomUUID();
        ArchivoEntity privado = ArchivoEntity.builder()
                .id(fileId)
                .tenantId("tenant-123")
                .modulo("ACREDITACIONES")
                .nombreOriginal("ine.pdf")
                .storageKey("private/tenants/tenant-123/ACREDITACIONES/" + fileId + ".pdf")
                .bucketName("test-bucket")
                .esPublico(false)
                .eliminado(false)
                .creadoPor("usr-owner")
                .build();

        when(archivoRepository.findActiveById(fileId)).thenReturn(Optional.of(privado));
        MockMultipartFile file = new MockMultipartFile("file", "fake.pdf", "application/pdf", new byte[]{1, 2});

        assertThrows(FileStorageException.class,
                () -> storageService.getFileMetadata(fileId, "tenant-123", "usr-other", false));
        assertThrows(FileStorageException.class,
                () -> storageService.generatePresignedDownloadUrl(fileId, "tenant-123", "usr-other", "127.0.0.1", false));
        assertThrows(FileStorageException.class,
                () -> storageService.replaceFile(fileId, file, "usr-other", "tenant-123", "127.0.0.1", false));
        assertThrows(FileStorageException.class,
                () -> storageService.deleteFile(fileId, false, "tenant-123", "usr-other", "127.0.0.1", false));
    }

    @Test
    @DisplayName("DIN-02: admin sí puede consultar/eliminar archivo privado y otro usuario puede leer archivo público pero no modificarlo")
    void shouldAllowAdminAndPublicReadOnly() {
        UUID privateId = UUID.randomUUID();
        ArchivoEntity privado = ArchivoEntity.builder()
                .id(privateId)
                .tenantId("tenant-123")
                .modulo("ACREDITACIONES")
                .nombreOriginal("ine.pdf")
                .storageKey("private/tenants/tenant-123/ACREDITACIONES/" + privateId + ".pdf")
                .bucketName("test-bucket")
                .esPublico(false)
                .eliminado(false)
                .creadoPor("usr-owner")
                .build();

        UUID publicId = UUID.randomUUID();
        ArchivoEntity publico = ArchivoEntity.builder()
                .id(publicId)
                .tenantId("tenant-123")
                .modulo("IMAGEN")
                .nombreOriginal("banner.png")
                .storageKey("public/tenants/tenant-123/IMAGEN/" + publicId + ".png")
                .bucketName("test-bucket")
                .esPublico(true)
                .eliminado(false)
                .creadoPor("usr-owner")
                .build();

        when(archivoRepository.findActiveById(privateId)).thenReturn(Optional.of(privado));
        when(archivoRepository.findActiveById(publicId)).thenReturn(Optional.of(publico));
        when(archivoRepository.save(any(ArchivoEntity.class))).thenAnswer(i -> i.getArgument(0));

        assertEquals(privateId, storageService.getFileMetadata(privateId, "tenant-123", "usr-admin", true).getId());
        storageService.deleteFile(privateId, false, "tenant-123", "usr-admin", "127.0.0.1", true);
        assertTrue(privado.getEliminado());

        assertEquals(publicId, storageService.getFileMetadata(publicId, "tenant-123", "usr-other", false).getId());
        assertThrows(FileStorageException.class,
                () -> storageService.deleteFile(publicId, false, "tenant-123", "usr-other", "127.0.0.1", false));
    }
}
