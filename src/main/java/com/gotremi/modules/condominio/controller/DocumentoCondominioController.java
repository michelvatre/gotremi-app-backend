package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.modules.condominio.dto.DocumentoCondominioDTO;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.service.DocumentoCondominioService;
import com.gotremi.modules.condominio.util.TenantSecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/condominio/documentos")
@RequiredArgsConstructor
@Tag(name = "Documentos y Transparencia", description = "Repositorio documental del condominio (Reglamentos, Actas de Asamblea, Balances)")
public class DocumentoCondominioController {

        public static final String FIELD_CREATED_AT = "createdAt";

        private final DocumentoCondominioService documentoService;

        @PostMapping
        @PreAuthorize("hasAuthority('documentos:create')")
        @Operation(summary = "Publicar documento en el repositorio del condominio", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<DocumentoCondominioDTO>> publicarDocumento(
                        @Valid @RequestBody DocumentoCondominioDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                DocumentoCondominioDTO response = documentoService.publicarDocumento(requestDTO, tenantId, usuarioId);

                return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                                response,
                                CondominioErrorCode.SUCCESS_DOCUMENTO.getCodError(),
                                "Documento publicado exitosamente."));
        }

        @GetMapping
        @PreAuthorize("hasAuthority('documentos:read')")
        @Operation(summary = "Listar documentos públicos del condominio con paginación", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<DocumentoCondominioDTO>>> listarDocumentos(
                        @RequestParam(name = "soloPublicos", defaultValue = "true") boolean soloPublicos,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                                Sort.by(Sort.Direction.DESC, FIELD_CREATED_AT));

                Page<DocumentoCondominioDTO> response = documentoService.listarDocumentos(tenantId, soloPublicos,
                                pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DOCUMENTO.getCodError(),
                                CondominioErrorCode.SUCCESS_DOCUMENTO.getDefaultMessage()));
        }

        @PutMapping("/{id}")
        @PreAuthorize("hasAuthority('documentos:update')")
        @Operation(summary = "Actualizar documento en el repositorio del condominio", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<DocumentoCondominioDTO>> actualizarDocumento(
                        @PathVariable UUID id,
                        @Valid @RequestBody DocumentoCondominioDTO requestDTO,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                DocumentoCondominioDTO response = documentoService.actualizarDocumento(id, requestDTO, tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DOCUMENTO.getCodError(),
                                "Documento actualizado exitosamente."));
        }

        @DeleteMapping("/{id}")
        @PreAuthorize("hasAuthority('documentos:delete')")
        @Operation(summary = "Eliminar documento del repositorio", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Void>> eliminarDocumento(
                        @PathVariable UUID id,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

                documentoService.eliminarDocumento(id, tenantId, usuarioId);

                return ResponseEntity.ok(ApiResponse.success(
                                null,
                                CondominioErrorCode.SUCCESS_DOCUMENTO.getCodError(),
                                "Documento eliminado exitosamente."));
        }
}
