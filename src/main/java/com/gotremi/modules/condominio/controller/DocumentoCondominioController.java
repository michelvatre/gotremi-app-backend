package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.core.storage.dto.FileDownloadDTO;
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
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/condominio/documentos")
@RequiredArgsConstructor
@Tag(name = "Documentos y Transparencia", description = "Repositorio documental del condominio (Reglamentos, Actas de Asamblea, Balances)")
public class DocumentoCondominioController {

        public static final String FIELD_CREATED_AT = "createdAt";

        private static final Set<String> CAMPOS_ORDEN_DOCUMENTOS = Set.of(
                        FIELD_CREATED_AT,
                        "updatedAt",
                        "titulo",
                        "categoria");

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
                String clientIp = extractClientIp(request);

                DocumentoCondominioDTO response = documentoService.publicarDocumento(requestDTO, tenantId, usuarioId, clientIp);

                return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                                response,
                                CondominioErrorCode.SUCCESS_DOCUMENTO.getCodError(),
                                "Documento publicado exitosamente."));
        }

        @GetMapping
        @PreAuthorize("hasAuthority('documentos:read')")
        @Operation(summary = "Listar documentos del condominio con filtros avanzados y control estricto de visibilidad", description = "Para residentes fuerza automáticamente esPublicoResidentes=true ignorando parámetros manipulados; administradores pueden filtrar públicos/internos", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Page<DocumentoCondominioDTO>>> listarDocumentos(
                        @RequestParam(name = "search", required = false) String search,
                        @RequestParam(name = "categoria", required = false) String categoria,
                        @RequestParam(name = "soloPublicos", required = false) Boolean soloPublicos,
                        @RequestParam(name = "esPublicoResidentes", required = false) Boolean esPublicoResidentes,
                        @RequestParam(name = "fechaDesde", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaDesde,
                        @RequestParam(name = "fechaHasta", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaHasta,
                        @RequestParam(name = "page", defaultValue = "0") int page,
                        @RequestParam(name = "size", defaultValue = "20") int size,
                        @RequestParam(name = "sortBy", defaultValue = FIELD_CREATED_AT) String sortBy,
                        @RequestParam(name = "direction", defaultValue = "DESC") String direction,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                boolean esAdmin = esAdministradorDocumentos(authentication);
                Pageable pageable = construirPageable(page, size, sortBy, direction);

                Boolean visibilidadFiltro = resolverFiltroVisibilidad(esAdmin, esPublicoResidentes, soloPublicos);

                Page<DocumentoCondominioDTO> response = documentoService.listarDocumentos(
                                search, categoria, visibilidadFiltro, fechaDesde, fechaHasta, tenantId, esAdmin, pageable);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DOCUMENTO.getCodError(),
                                CondominioErrorCode.SUCCESS_DOCUMENTO.getDefaultMessage()));
        }

        @GetMapping("/categorias")
        @PreAuthorize("hasAuthority('documentos:read')")
        @Operation(summary = "Listar categorías documentales disponibles en el condominio", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<List<String>>> listarCategorias(
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                boolean esAdmin = esAdministradorDocumentos(authentication);

                List<String> categorias = documentoService.listarCategorias(tenantId, esAdmin);

                return ResponseEntity.ok(ApiResponse.success(
                                categorias,
                                CondominioErrorCode.SUCCESS_DOCUMENTO.getCodError(),
                                "Categorías documentales recuperadas exitosamente."));
        }

        @GetMapping("/{id}")
        @PreAuthorize("hasAuthority('documentos:read')")
        @Operation(summary = "Consultar detalle de documento por ID (validando visibilidad por rol)", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<DocumentoCondominioDTO>> obtenerDocumentoPorId(
                        @PathVariable UUID id,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                boolean esAdmin = esAdministradorDocumentos(authentication);

                DocumentoCondominioDTO response = documentoService.obtenerDocumentoPorId(id, tenantId, esAdmin);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DOCUMENTO.getCodError(),
                                "Documento consultado exitosamente."));
        }

        @GetMapping("/{id}/descargar")
        @PreAuthorize("hasAuthority('documentos:read')")
        @Operation(summary = "Descargar o previsualizar documento vía proxy seguro del backend", description = "Soporta documentos públicos y privados en R2 validando JWT, tenant y visibilidad del documento", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<byte[]> descargarDocumento(
                        @PathVariable UUID id,
                        @RequestParam(name = "inline", defaultValue = "false") boolean inline,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                boolean esAdmin = esAdministradorDocumentos(authentication);
                String clientIp = extractClientIp(request);

                FileDownloadDTO archivo = documentoService.descargarDocumento(id, tenantId, usuarioId, esAdmin, clientIp);

                MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
                if (archivo.mimeType() != null && !archivo.mimeType().isBlank()) {
                        try {
                                mediaType = MediaType.parseMediaType(archivo.mimeType());
                        } catch (Exception ignored) {
                                mediaType = MediaType.APPLICATION_OCTET_STREAM;
                        }
                }

                String safeFilename = sanitizarFilename(archivo.filename());
                ContentDisposition disposition = (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                                .filename(safeFilename, StandardCharsets.UTF_8)
                                .build();

                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(mediaType);
                headers.setContentDisposition(disposition);
                headers.setContentLength(archivo.sizeBytes());
                headers.add("X-Content-Type-Options", "nosniff");

                return new ResponseEntity<>(archivo.content(), headers, HttpStatus.OK);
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
                String clientIp = extractClientIp(request);

                DocumentoCondominioDTO response = documentoService.actualizarDocumento(id, requestDTO, tenantId, usuarioId, clientIp);

                return ResponseEntity.ok(ApiResponse.success(
                                response,
                                CondominioErrorCode.SUCCESS_DOCUMENTO.getCodError(),
                                "Documento actualizado exitosamente."));
        }

        @DeleteMapping("/{id}")
        @PreAuthorize("hasAuthority('documentos:delete')")
        @Operation(summary = "Eliminar documento del repositorio y purgar archivo en Storage", security = @SecurityRequirement(name = "BearerAuth"))
        public ResponseEntity<ApiResponse<Void>> eliminarDocumento(
                        @PathVariable UUID id,
                        @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
                        Authentication authentication,
                        HttpServletRequest request) {
                String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
                UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);
                String clientIp = extractClientIp(request);

                documentoService.eliminarDocumento(id, tenantId, usuarioId, clientIp);

                return ResponseEntity.ok(ApiResponse.success(
                                null,
                                CondominioErrorCode.SUCCESS_DOCUMENTO.getCodError(),
                                "Documento eliminado exitosamente."));
        }

        private Boolean resolverFiltroVisibilidad(
                        boolean esAdmin,
                        Boolean esPublicoResidentes,
                        Boolean soloPublicos) {
                if (!esAdmin) {
                        return Boolean.TRUE;
                }
                if (esPublicoResidentes != null) {
                        return esPublicoResidentes;
                }
                if (Boolean.TRUE.equals(soloPublicos)) {
                        return Boolean.TRUE;
                }
                return null;
        }

        private boolean esAdministradorDocumentos(Authentication authentication) {
                if (authentication == null || authentication.getAuthorities() == null) {
                        return false;
                }
                return authentication.getAuthorities().stream()
                                .anyMatch(a -> {
                                        String auth = a.getAuthority();
                                        return "documentos:create".equals(auth)
                                                        || "documentos:update".equals(auth)
                                                        || "documentos:delete".equals(auth);
                                });
        }

        private Pageable construirPageable(int page, int size, String sortBy, String direction) {
                String campoOrden = (sortBy != null && CAMPOS_ORDEN_DOCUMENTOS.contains(sortBy))
                                ? sortBy
                                : FIELD_CREATED_AT;
                Sort.Direction dir = "ASC".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
                return PageRequest.of(
                                Math.max(0, page),
                                Math.min(100, Math.max(1, size)),
                                Sort.by(dir, campoOrden));
        }

        private String extractClientIp(HttpServletRequest request) {
                if (request == null) {
                        return "127.0.0.1";
                }
                String forwarded = request.getHeader("X-Forwarded-For");
                if (forwarded != null && !forwarded.isBlank()) {
                        return forwarded.split(",")[0].trim();
                }
                return request.getRemoteAddr();
        }

        private String sanitizarFilename(String filename) {
                if (filename == null || filename.isBlank()) {
                        return "documento.bin";
                }
                return filename.replaceAll("[\\r\\n\"\\\\]", "_");
        }
}
