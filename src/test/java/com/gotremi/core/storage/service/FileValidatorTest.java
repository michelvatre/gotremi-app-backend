package com.gotremi.core.storage.service;

import com.gotremi.core.config.StorageProperties;
import com.gotremi.core.storage.exception.FileErrorCode;
import com.gotremi.core.storage.exception.FileStorageException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FileValidatorTest {

    private FileValidator fileValidator;

    @BeforeEach
    void setUp() {
        StorageProperties properties = new StorageProperties();

        StorageProperties.CategoryProperties imageCat = new StorageProperties.CategoryProperties();
        imageCat.setAllowedMimes(List.of("image/jpeg", "image/png", "image/webp"));
        imageCat.setMaxSizeMb(5);

        StorageProperties.CategoryProperties docCat = new StorageProperties.CategoryProperties();
        docCat.setAllowedMimes(List.of("application/pdf", "text/plain"));
        docCat.setMaxSizeMb(10);

        StorageProperties.CategoryProperties videoCat = new StorageProperties.CategoryProperties();
        videoCat.setAllowedMimes(List.of("video/mp4", "video/quicktime", "video/x-m4v", "video/webm"));
        videoCat.setMaxSizeMb(250);

        StorageProperties.CategoryProperties evidenciaCat = new StorageProperties.CategoryProperties();
        evidenciaCat.setAllowedMimes(List.of("image/jpeg", "image/png", "image/webp", "image/heic", "video/mp4", "video/quicktime", "video/x-m4v", "application/pdf"));
        evidenciaCat.setMaxSizeMb(250);

        StorageProperties.CategoryProperties acreditacionesCat = new StorageProperties.CategoryProperties();
        acreditacionesCat.setAllowedMimes(List.of(
                "application/pdf",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/x-tika-ooxml",
                "image/jpeg",
                "image/png"
        ));
        acreditacionesCat.setMaxSizeMb(20);

        properties.setCategories(Map.of(
                "IMAGEN", imageCat,
                "DOCUMENTO", docCat,
                "GENERAL", imageCat,
                "VIDEO", videoCat,
                "EVIDENCIAS_CARGO", evidenciaCat,
                "ACREDITACIONES", acreditacionesCat
        ));

        fileValidator = new FileValidator(properties);
    }

    @Test
    @DisplayName("Debe rechazar archivo vacío con código COF-VAL-001")
    void shouldRejectEmptyFile() {
        MockMultipartFile emptyFile = new MockMultipartFile("file", "test.jpg", "image/jpeg", new byte[0]);

        FileStorageException ex = assertThrows(FileStorageException.class, () ->
                fileValidator.validateAndInspect(emptyFile, "IMAGEN"));

        assertEquals(FileErrorCode.ERR_FILE_EMPTY.getCodError(), ex.getCodError());
    }

    @Test
    @DisplayName("Debe detectar y rechazar un shell script disfrazado de JPG (Magic Bytes) con código COF-VAL-002")
    void shouldRejectShellScriptDisguisedAsJpg() {
        byte[] shellScriptBytes = "#!/bin/bash\necho 'Hacked!'\nrm -rf /".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile maliciousFile = new MockMultipartFile(
                "file",
                "juanFoto.jpg",
                "image/jpeg", // Header manipulado por el cliente
                shellScriptBytes
        );

        FileStorageException ex = assertThrows(FileStorageException.class, () ->
                fileValidator.validateAndInspect(maliciousFile, "IMAGEN"));

        assertEquals(FileErrorCode.ERR_MAGIC_BYTES_MISMATCH.getCodError(), ex.getCodError());
    }

    @Test
    @DisplayName("Debe aceptar y validar correctamente una imagen PNG real")
    void shouldAcceptValidPngImage() {
        // Cabecera binaria mágica estándar de PNG (89 50 4E 47 0D 0A 1A 0A)
        byte[] pngBytes = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D};
        MockMultipartFile validPng = new MockMultipartFile("file", "avatar.png", "image/png", pngBytes);

        FileValidator.ValidationResult result = fileValidator.validateAndInspect(validPng, "IMAGEN");

        assertNotNull(result);
        assertEquals("image/png", result.getDetectedMimeType());
        assertEquals("png", result.getSanitizedExtension());
        assertNotNull(result.getChecksumSha256());
    }

    @Test
    @DisplayName("Debe rechazar archivos que exceden el tamaño máximo por categoría con código COF-VAL-003")
    void shouldRejectOversizedFile() {
        // 6 MB para categoría IMAGEN con límite de 5 MB
        byte[] largeBytes = new byte[6 * 1024 * 1024];
        MockMultipartFile largeFile = new MockMultipartFile("file", "large.png", "image/png", largeBytes);

        FileStorageException ex = assertThrows(FileStorageException.class, () ->
                fileValidator.validateAndInspect(largeFile, "IMAGEN"));

        assertEquals(FileErrorCode.ERR_FILE_SIZE_EXCEEDED.getCodError(), ex.getCodError());
    }

    @Test
    @DisplayName("Debe rechazar categorías no configuradas con código COF-VAL-004")
    void shouldRejectUnknownCategory() {
        byte[] dummyBytes = "test content".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile("file", "test.txt", "text/plain", dummyBytes);

        FileStorageException ex = assertThrows(FileStorageException.class, () ->
                fileValidator.validateAndInspect(file, "CATEGORIA_INEXISTENTE"));

        assertEquals(FileErrorCode.ERR_CATEGORY_NOT_FOUND.getCodError(), ex.getCodError());
    }

    @Test
    @DisplayName("Debe aceptar y validar un video QuickTime (.mov) de iPhone en categoría VIDEO y EVIDENCIAS_CARGO")
    void shouldAcceptValidQuickTimeMovVideo() {
        // Cabecera binaria QuickTime atom ftypqt  (20 bytes)
        byte[] movBytes = new byte[]{
                0x00, 0x00, 0x00, 0x14, // atom length: 20
                0x66, 0x74, 0x79, 0x70, // 'ftyp'
                0x71, 0x74, 0x20, 0x20, // 'qt  '
                0x00, 0x00, 0x02, 0x00, // minor version
                0x71, 0x74, 0x20, 0x20, // compatible brand 'qt  '
                0x00, 0x00, 0x00, 0x08, // moov atom length: 8
                0x6d, 0x6f, 0x6f, 0x76  // 'moov'
        };
        MockMultipartFile movFile = new MockMultipartFile("file", "evidencia_porton.mov", "video/quicktime", movBytes);

        FileValidator.ValidationResult result = fileValidator.validateAndInspect(movFile, "EVIDENCIAS_CARGO");

        assertNotNull(result);
        assertEquals("video/quicktime", result.getDetectedMimeType());
        assertEquals("mov", result.getSanitizedExtension());
        assertNotNull(result.getChecksumSha256());
    }

    @Test
    @DisplayName("Debe aceptar un archivo .docx (OOXML) válido en la categoría ACREDITACIONES y rechazar un script renombrado a .docx")
    void shouldAcceptValidDocxAndRejectFakeDocxInAcreditaciones() throws Exception {
        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        try (java.util.zip.ZipOutputStream zos = new java.util.zip.ZipOutputStream(baos)) {
            zos.putNextEntry(new java.util.zip.ZipEntry("[Content_Types].xml"));
            zos.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"></Types>".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
            zos.putNextEntry(new java.util.zip.ZipEntry("word/document.xml"));
            zos.write("<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"></w:document>".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }

        MockMultipartFile validDocx = new MockMultipartFile(
                "file",
                "CV_Michel_Valencia_Trejo.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                baos.toByteArray()
        );

        FileValidator.ValidationResult result = fileValidator.validateAndInspect(validDocx, "ACREDITACIONES");
        assertNotNull(result);
        assertEquals("application/vnd.openxmlformats-officedocument.wordprocessingml.document", result.getDetectedMimeType());
        assertEquals("docx", result.getSanitizedExtension());

        MockMultipartFile fakeDocx = new MockMultipartFile(
                "file",
                "malicious.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "#!/bin/bash\necho pwned".getBytes(StandardCharsets.UTF_8)
        );
        FileStorageException ex = assertThrows(FileStorageException.class, () ->
                fileValidator.validateAndInspect(fakeDocx, "ACREDITACIONES"));
        assertEquals(FileErrorCode.ERR_MAGIC_BYTES_MISMATCH.getCodError(), ex.getCodError());
    }

    @Test
    @DisplayName("Debe validar metadatos para presign upload (OK, MIME no permitido y tamaño excedido)")
    void shouldValidatePresignMetadata() {
        FileValidator.PresignMetadataValidation ok = fileValidator.validatePresignMetadata(
                "evidencia-porton.mp4", "video/mp4; codecs=avc1", 50L * 1024 * 1024, "EVIDENCIAS_CARGO");
        assertEquals("video/mp4", ok.getNormalizedMimeType());
        assertEquals("mp4", ok.getSanitizedExtension());

        FileStorageException badMime = assertThrows(FileStorageException.class, () ->
                fileValidator.validatePresignMetadata("script.sh", "application/x-sh", 1024L, "EVIDENCIAS_CARGO"));
        assertEquals(FileErrorCode.ERR_MAGIC_BYTES_MISMATCH.getCodError(), badMime.getCodError());

        FileStorageException tooBig = assertThrows(FileStorageException.class, () ->
                fileValidator.validatePresignMetadata("huge.mp4", "video/mp4", 300L * 1024 * 1024, "EVIDENCIAS_CARGO"));
        assertEquals(FileErrorCode.ERR_FILE_SIZE_EXCEEDED.getCodError(), tooBig.getCodError());
    }

    @Test
    @DisplayName("Debe validar Magic Bytes desde cabecera parcial de 8KB y rechazar spoofing")
    void shouldValidateMagicBytesFromSample() {
        byte[] pngHeader = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D};
        String detected = fileValidator.validateMagicBytesFromSample(pngHeader, "foto.png", "IMAGEN");
        assertEquals("image/png", detected);

        byte[] fakeMp4 = "#!/bin/bash\necho evil".getBytes(StandardCharsets.UTF_8);
        FileStorageException spoof = assertThrows(FileStorageException.class, () ->
                fileValidator.validateMagicBytesFromSample(fakeMp4, "video.mp4", "EVIDENCIAS_CARGO"));
        assertEquals(FileErrorCode.ERR_MAGIC_BYTES_MISMATCH.getCodError(), spoof.getCodError());
    }
}
