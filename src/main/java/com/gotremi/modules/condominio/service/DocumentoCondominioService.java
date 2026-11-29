package com.gotremi.modules.condominio.service;

import com.gotremi.modules.condominio.dto.DocumentoCondominioDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface DocumentoCondominioService {

    DocumentoCondominioDTO publicarDocumento(DocumentoCondominioDTO dto, String tenantId, UUID usuarioId);

    DocumentoCondominioDTO actualizarDocumento(UUID id, DocumentoCondominioDTO dto, String tenantId, UUID usuarioId);

    Page<DocumentoCondominioDTO> listarDocumentos(String tenantId, boolean soloPublicos, Pageable pageable);

    void eliminarDocumento(UUID id, String tenantId, UUID usuarioId);
}
