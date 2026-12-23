package com.gotremi.modules.condominio.service;

import com.gotremi.core.storage.dto.FileDownloadDTO;
import com.gotremi.modules.condominio.dto.DocumentoCondominioDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface DocumentoCondominioService {

    DocumentoCondominioDTO publicarDocumento(DocumentoCondominioDTO dto, String tenantId, UUID usuarioId);

    DocumentoCondominioDTO publicarDocumento(DocumentoCondominioDTO dto, String tenantId, UUID usuarioId, String clientIp);

    DocumentoCondominioDTO actualizarDocumento(UUID id, DocumentoCondominioDTO dto, String tenantId, UUID usuarioId);

    DocumentoCondominioDTO actualizarDocumento(UUID id, DocumentoCondominioDTO dto, String tenantId, UUID usuarioId, String clientIp);

    DocumentoCondominioDTO obtenerDocumentoPorId(UUID id, String tenantId, boolean esAdmin);

    FileDownloadDTO descargarDocumento(UUID id, String tenantId, UUID usuarioId, boolean esAdmin, String clientIp);

    Page<DocumentoCondominioDTO> listarDocumentos(String tenantId, boolean soloPublicos, Pageable pageable);

    Page<DocumentoCondominioDTO> listarDocumentos(
            String search,
            String categoria,
            Boolean esPublicoResidentes,
            LocalDate fechaDesde,
            LocalDate fechaHasta,
            String tenantId,
            boolean esAdmin,
            Pageable pageable);

    List<String> listarCategorias(String tenantId, boolean esAdmin);

    void eliminarDocumento(UUID id, String tenantId, UUID usuarioId);

    void eliminarDocumento(UUID id, String tenantId, UUID usuarioId, String clientIp);
}
