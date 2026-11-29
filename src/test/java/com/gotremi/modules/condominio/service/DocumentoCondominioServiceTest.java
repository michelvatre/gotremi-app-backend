package com.gotremi.modules.condominio.service;

import com.gotremi.core.storage.service.FileStorageService;
import com.gotremi.modules.condominio.dto.DocumentoCondominioDTO;
import com.gotremi.modules.condominio.entity.DocumentoCondominioEntity;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.DocumentoCondominioRepository;
import com.gotremi.modules.condominio.service.impl.DocumentoCondominioServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentoCondominioServiceTest {

    @Mock
    private DocumentoCondominioRepository documentoRepository;

    @Mock
    private FileStorageService fileStorageService;

    @InjectMocks
    private DocumentoCondominioServiceImpl documentoService;

    private final String tenantId = "tenant-condo-1";
    private final UUID usuarioId = UUID.randomUUID();
    private final UUID documentoId = UUID.randomUUID();

    private DocumentoCondominioEntity existingDocumento;

    @BeforeEach
    void setUp() {
        existingDocumento = DocumentoCondominioEntity.builder()
                .id(documentoId)
                .tenantId(tenantId)
                .titulo("Reglamento Interno 2026")
                .categoria("REGLAMENTOS")
                .descripcion("Reglamento general del condominio")
                .archivoUrl("https://pub.gotremi.com/public/tenants/tenant-condo-1/GENERAL/old-file.pdf")
                .esPublicoResidentes(true)
                .createdAt(OffsetDateTime.now())
                .updatedAt(OffsetDateTime.now())
                .createdBy(usuarioId)
                .build();
    }

    @Test
    @DisplayName("Debe publicar un documento en el repositorio exitosamente")
    void shouldPublicarDocumentoSuccessfully() {
        DocumentoCondominioDTO dto = DocumentoCondominioDTO.builder()
                .titulo("Acta de Asamblea Enero 2026")
                .categoria("ASAMBLEAS")
                .descripcion("Minuta de la asamblea ordinaria")
                .archivoUrl("https://pub.gotremi.com/public/tenants/tenant-condo-1/GENERAL/acta-1.pdf")
                .esPublicoResidentes(true)
                .build();

        when(documentoRepository.save(any(DocumentoCondominioEntity.class))).thenAnswer(inv -> {
            DocumentoCondominioEntity saved = inv.getArgument(0);
            saved.setId(UUID.randomUUID());
            saved.setCreatedAt(OffsetDateTime.now());
            return saved;
        });

        DocumentoCondominioDTO result = documentoService.publicarDocumento(dto, tenantId, usuarioId);

        assertNotNull(result);
        assertNotNull(result.getId());
        assertEquals("Acta de Asamblea Enero 2026", result.getTitulo());
        assertEquals("ASAMBLEAS", result.getCategoria());
        assertEquals(dto.getArchivoUrl(), result.getArchivoUrl());
        verify(documentoRepository).save(any(DocumentoCondominioEntity.class));
    }

    @Test
    @DisplayName("Debe actualizar documento y limpiar archivo anterior de storage cuando la URL cambia")
    void shouldActualizarDocumentoAndCleanOldStorageFileWhenUrlChanges() {
        DocumentoCondominioDTO updateDto = DocumentoCondominioDTO.builder()
                .titulo("Reglamento Interno Actualizado 2026")
                .categoria("REGLAMENTOS")
                .descripcion("Reglamento con adenda")
                .archivoUrl("https://pub.gotremi.com/public/tenants/tenant-condo-1/GENERAL/new-file.pdf")
                .esPublicoResidentes(true)
                .build();

        when(documentoRepository.findByTenantIdAndId(tenantId, documentoId))
                .thenReturn(Optional.of(existingDocumento));
        when(documentoRepository.save(any(DocumentoCondominioEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        DocumentoCondominioDTO result = documentoService.actualizarDocumento(documentoId, updateDto, tenantId, usuarioId);

        assertNotNull(result);
        assertEquals("Reglamento Interno Actualizado 2026", result.getTitulo());
        assertEquals("https://pub.gotremi.com/public/tenants/tenant-condo-1/GENERAL/new-file.pdf", result.getArchivoUrl());

        // Verificar que se invocó la limpieza del archivo viejo
        verify(fileStorageService).deleteFileByUrl(
                eq("https://pub.gotremi.com/public/tenants/tenant-condo-1/GENERAL/old-file.pdf"),
                eq(true),
                eq(tenantId),
                eq(usuarioId.toString()),
                anyString()
        );
    }

    @Test
    @DisplayName("Debe actualizar metadatos sin borrar archivo si la URL no cambió")
    void shouldActualizarDocumentoWithoutCleaningStorageWhenUrlDoesNotChange() {
        DocumentoCondominioDTO updateDto = DocumentoCondominioDTO.builder()
                .titulo("Reglamento Interno - Solo Corrección de Título")
                .categoria("REGLAMENTOS")
                .descripcion("Descripción corregida")
                .archivoUrl(existingDocumento.getArchivoUrl()) // Misma URL
                .esPublicoResidentes(true)
                .build();

        when(documentoRepository.findByTenantIdAndId(tenantId, documentoId))
                .thenReturn(Optional.of(existingDocumento));
        when(documentoRepository.save(any(DocumentoCondominioEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        DocumentoCondominioDTO result = documentoService.actualizarDocumento(documentoId, updateDto, tenantId, usuarioId);

        assertNotNull(result);
        assertEquals("Reglamento Interno - Solo Corrección de Título", result.getTitulo());
        verify(fileStorageService, never()).deleteFileByUrl(anyString(), anyBoolean(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Debe lanzar excepción al actualizar documento inexistente")
    void shouldThrowWhenUpdatingNonExistingDocumento() {
        UUID nonExistingId = UUID.randomUUID();
        when(documentoRepository.findByTenantIdAndId(tenantId, nonExistingId))
                .thenReturn(Optional.empty());

        DocumentoCondominioDTO updateDto = DocumentoCondominioDTO.builder()
                .titulo("Test")
                .categoria("REGLAMENTOS")
                .archivoUrl("url")
                .build();

        CondominioException ex = assertThrows(CondominioException.class, () ->
                documentoService.actualizarDocumento(nonExistingId, updateDto, tenantId, usuarioId));

        assertEquals(CondominioErrorCode.ERR_DOCS_NOT_FOUND.getCodError(), ex.getCodError());
    }

    @Test
    @DisplayName("Debe eliminar documento de BD y limpiar archivo físico del storage")
    void shouldEliminarDocumentoAndCleanStorage() {
        when(documentoRepository.findByTenantIdAndId(tenantId, documentoId))
                .thenReturn(Optional.of(existingDocumento));

        documentoService.eliminarDocumento(documentoId, tenantId, usuarioId);

        verify(documentoRepository).delete(existingDocumento);
        verify(fileStorageService).deleteFileByUrl(
                eq(existingDocumento.getArchivoUrl()),
                eq(true),
                eq(tenantId),
                eq(usuarioId.toString()),
                anyString()
        );
    }

    @Test
    @DisplayName("Debe lanzar excepción al eliminar documento no encontrado")
    void shouldThrowWhenDeletingNonExistingDocumento() {
        UUID nonExistingId = UUID.randomUUID();
        when(documentoRepository.findByTenantIdAndId(tenantId, nonExistingId))
                .thenReturn(Optional.empty());

        CondominioException ex = assertThrows(CondominioException.class, () ->
                documentoService.eliminarDocumento(nonExistingId, tenantId, usuarioId));

        assertEquals(CondominioErrorCode.ERR_DOCS_NOT_FOUND.getCodError(), ex.getCodError());
        verify(documentoRepository, never()).delete(any());
        verify(fileStorageService, never()).deleteFileByUrl(anyString(), anyBoolean(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Debe listar documentos filtrando solo públicos o todos")
    void shouldListarDocumentos() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<DocumentoCondominioEntity> page = new PageImpl<>(List.of(existingDocumento));

        when(documentoRepository.findByTenantIdAndEsPublicoResidentesTrue(tenantId, pageable))
                .thenReturn(page);
        when(documentoRepository.findByTenantId(tenantId, pageable))
                .thenReturn(page);

        Page<DocumentoCondominioDTO> publicos = documentoService.listarDocumentos(tenantId, true, pageable);
        assertNotNull(publicos);
        assertEquals(1, publicos.getTotalElements());

        Page<DocumentoCondominioDTO> todos = documentoService.listarDocumentos(tenantId, false, pageable);
        assertNotNull(todos);
        assertEquals(1, todos.getTotalElements());
    }
}
