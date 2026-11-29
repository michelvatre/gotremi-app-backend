package com.gotremi.core.storage.service;

import com.gotremi.core.config.StorageProperties;
import com.gotremi.core.storage.dto.FileResponseDTO;
import com.gotremi.core.storage.dto.FileUploadRequestDTO;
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
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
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
}
