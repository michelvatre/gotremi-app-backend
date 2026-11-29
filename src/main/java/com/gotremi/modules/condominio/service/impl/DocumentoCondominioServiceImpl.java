package com.gotremi.modules.condominio.service.impl;

import com.gotremi.core.storage.service.FileStorageService;
import com.gotremi.modules.condominio.dto.DocumentoCondominioDTO;
import com.gotremi.modules.condominio.entity.DocumentoCondominioEntity;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.repository.DocumentoCondominioRepository;
import com.gotremi.modules.condominio.service.DocumentoCondominioService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentoCondominioServiceImpl implements DocumentoCondominioService {

    private final DocumentoCondominioRepository documentoRepository;
    private final FileStorageService fileStorageService;

    @Override
    @Transactional
    public DocumentoCondominioDTO publicarDocumento(DocumentoCondominioDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/2 - Publicando documento en repositorio de condominio. tenantId={}, titulo={}", tenantId, dto.getTitulo());

        DocumentoCondominioEntity entity = DocumentoCondominioEntity.builder()
                .tenantId(tenantId)
                .titulo(dto.getTitulo().trim())
                .categoria(dto.getCategoria().trim())
                .descripcion(dto.getDescripcion())
                .archivoUrl(dto.getArchivoUrl().trim())
                .esPublicoResidentes(dto.getEsPublicoResidentes() != null ? dto.getEsPublicoResidentes() : true)
                .createdBy(usuarioId)
                .build();

        DocumentoCondominioEntity saved = documentoRepository.save(entity);
        log.info("Paso 2/2 - Documento publicado exitosamente. id={}, tenantId={}", saved.getId(), tenantId);

        return toDTO(saved);
    }

    @Override
    @Transactional
    public DocumentoCondominioDTO actualizarDocumento(UUID id, DocumentoCondominioDTO dto, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/3 - Buscando documento existente para actualización. id={}, tenantId={}", id, tenantId);
        DocumentoCondominioEntity entity = documentoRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_DOCS_NOT_FOUND));

        String oldArchivoUrl = entity.getArchivoUrl();
        String newArchivoUrl = dto.getArchivoUrl() != null ? dto.getArchivoUrl().trim() : oldArchivoUrl;

        // Si el archivo cambió, eliminar el archivo anterior del storage para evitar basura huérfana
        if (!Objects.equals(oldArchivoUrl, newArchivoUrl) && oldArchivoUrl != null && !oldArchivoUrl.isBlank()) {
            log.debug("Paso 2/3 - URL de archivo modificada. Limpiando archivo huérfano anterior de Storage. oldUrl={}", oldArchivoUrl);
            limpiarArchivoStorage(oldArchivoUrl, tenantId, usuarioId);
        }

        entity.setTitulo(dto.getTitulo().trim());
        entity.setCategoria(dto.getCategoria().trim());
        entity.setDescripcion(dto.getDescripcion());
        entity.setArchivoUrl(newArchivoUrl);
        if (dto.getEsPublicoResidentes() != null) {
            entity.setEsPublicoResidentes(dto.getEsPublicoResidentes());
        }
        entity.setUpdatedBy(usuarioId);

        DocumentoCondominioEntity updated = documentoRepository.save(entity);
        log.info("Paso 3/3 - Documento actualizado exitosamente. id={}, tenantId={}", updated.getId(), tenantId);

        return toDTO(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DocumentoCondominioDTO> listarDocumentos(String tenantId, boolean soloPublicos, Pageable pageable) {
        if (soloPublicos) {
            return documentoRepository.findByTenantIdAndEsPublicoResidentesTrue(tenantId, pageable).map(this::toDTO);
        }
        return documentoRepository.findByTenantId(tenantId, pageable).map(this::toDTO);
    }

    @Override
    @Transactional
    public void eliminarDocumento(UUID id, String tenantId, UUID usuarioId) {
        log.debug("Paso 1/2 - Buscando documento para eliminación. id={}, tenantId={}", id, tenantId);
        DocumentoCondominioEntity entity = documentoRepository.findByTenantIdAndId(tenantId, id)
                .orElseThrow(() -> new CondominioException(CondominioErrorCode.ERR_DOCS_NOT_FOUND));

        String archivoUrl = entity.getArchivoUrl();
        documentoRepository.delete(entity);

        log.debug("Paso 2/2 - Eliminando archivo físico/lógico asociado del storage. url={}", archivoUrl);
        limpiarArchivoStorage(archivoUrl, tenantId, usuarioId);

        log.info("Documento y archivo eliminados exitosamente. id={}, tenantId={}", id, tenantId);
    }

    private void limpiarArchivoStorage(String archivoUrl, String tenantId, UUID usuarioId) {
        if (archivoUrl == null || archivoUrl.isBlank()) {
            return;
        }
        try {
            fileStorageService.deleteFileByUrl(archivoUrl, true, tenantId, usuarioId != null ? usuarioId.toString() : "SYSTEM", "127.0.0.1");
        } catch (Exception e) {
            log.warn("No se pudo eliminar el archivo del storage ({}): {}", archivoUrl, e.getMessage());
        }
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
                .build();
    }
}
