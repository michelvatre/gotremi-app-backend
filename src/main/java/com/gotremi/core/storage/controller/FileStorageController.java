package com.gotremi.core.storage.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.core.response.ErrorNotificationResponse;
import com.gotremi.core.security.AdminAuthorityEvaluator;
import com.gotremi.core.storage.dto.FileDownloadDTO;
import com.gotremi.core.storage.dto.FileResponseDTO;
import com.gotremi.core.storage.dto.FileUploadRequestDTO;
import com.gotremi.core.storage.dto.PresignedUploadRequestDTO;
import com.gotremi.core.storage.dto.PresignedUploadResponseDTO;
import com.gotremi.core.storage.dto.PresignedUrlResponseDTO;
import com.gotremi.core.storage.exception.FileErrorCode;
import com.gotremi.core.storage.service.FileStorageService;
import com.gotremi.modules.condominio.util.TenantSecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/core/files")
@RequiredArgsConstructor
@Tag(name = "Core File Storage", description = "Servicio transversal para gestión y almacenamiento de archivos en Cloudflare R2")
public class FileStorageController {

    private final FileStorageService fileStorageService;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Subir archivo", description = "Carga un archivo a Cloudflare R2, valida Magic Bytes y registra metadatos en BD.", security = @SecurityRequirement(name = "BearerAuth"))
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Archivo subido exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Fallo de validación o Magic Bytes", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
    })
    public ResponseEntity<ApiResponse<FileResponseDTO>> uploadFile(
            @Parameter(description = "Archivo binario a subir", required = true) @RequestPart("file") MultipartFile file,
            @ModelAttribute FileUploadRequestDTO requestDTO,
            @Parameter(description = "Identificador de cliente / tenant (opcional, si no se envía se toma del token)") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String usuarioId = extractUserId(authentication);
        String tenantId = extractTenantId(xClientId, authentication, request);
        String clientIp = extractClientIp(request);

        FileResponseDTO response = fileStorageService.uploadFile(file, requestDTO, usuarioId, tenantId, clientIp);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.created(response, FileErrorCode.SUCCESS_UPLOAD.getCodError(),
                        FileErrorCode.SUCCESS_UPLOAD.getDefaultMessage()));
    }

    @PostMapping(value = "/upload/presign", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Iniciar carga directa a R2 (Presigned PUT URL)", description = "Valida metadatos, crea el registro en estado PENDING y devuelve una URL prefirmada PUT temporal para subir el binario directo desde el navegador a Cloudflare R2.", security = @SecurityRequirement(name = "BearerAuth"))
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "URL prefirmada generada exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Categoría, MIME o tamaño inválidos", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
    })
    public ResponseEntity<ApiResponse<PresignedUploadResponseDTO>> initPresignedUpload(
            @Valid @RequestBody PresignedUploadRequestDTO requestDTO,
            @Parameter(description = "Identificador de cliente / tenant (opcional, si no se envía se toma del token)") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String usuarioId = extractUserId(authentication);
        String tenantId = extractTenantId(xClientId, authentication, request);
        String clientIp = extractClientIp(request);

        PresignedUploadResponseDTO response = fileStorageService.initPresignedUpload(requestDTO, usuarioId, tenantId, clientIp);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.created(response, FileErrorCode.SUCCESS_PRESIGN_UPLOAD.getCodError(),
                        FileErrorCode.SUCCESS_PRESIGN_UPLOAD.getDefaultMessage()));
    }

    @PostMapping("/{id}/confirm")
    @Operation(summary = "Confirmar carga directa en R2", description = "Verifica mediante HeadObject y lectura parcial (8 KB) de Magic Bytes que el archivo subido directamente a R2 sea íntegro y legítimo, y lo activa en BD.", security = @SecurityRequirement(name = "BearerAuth"))
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Archivo confirmado y activado exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Archivo no encontrado en R2 o firma binaria inválida", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "Acceso denegado", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "410", description = "Sesión de carga expirada", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
    })
    public ResponseEntity<ApiResponse<FileResponseDTO>> confirmPresignedUpload(
            @PathVariable("id") UUID id,
            @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String usuarioId = extractUserId(authentication);
        String tenantId = extractTenantId(xClientId, authentication, request);
        String clientIp = extractClientIp(request);
        boolean esAdmin = AdminAuthorityEvaluator.isAdmin(authentication);

        FileResponseDTO response = fileStorageService.confirmPresignedUpload(id, usuarioId, tenantId, clientIp, esAdmin);

        return ResponseEntity.ok(ApiResponse.success(response, FileErrorCode.SUCCESS_CONFIRM_UPLOAD.getCodError(),
                FileErrorCode.SUCCESS_CONFIRM_UPLOAD.getDefaultMessage()));
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Reemplazar archivo", description = "Reemplaza el contenido binario de un archivo existente manteniendo su identificador.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<FileResponseDTO>> replaceFile(
            @PathVariable("id") UUID id,
            @RequestPart("file") MultipartFile file,
            @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String usuarioId = extractUserId(authentication);
        String tenantId = extractTenantId(xClientId, authentication, request);
        String clientIp = extractClientIp(request);
        boolean esAdmin = AdminAuthorityEvaluator.isAdmin(authentication);

        FileResponseDTO response = fileStorageService.replaceFile(id, file, usuarioId, tenantId, clientIp, esAdmin);

        return ResponseEntity.ok(ApiResponse.success(response, FileErrorCode.SUCCESS_UPDATE.getCodError(),
                FileErrorCode.SUCCESS_UPDATE.getDefaultMessage()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar metadatos", description = "Obtiene los metadatos y enlaces de acceso de un archivo.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<FileResponseDTO>> getFileMetadata(
            @PathVariable("id") UUID id,
            @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String usuarioId = extractUserId(authentication);
        String tenantId = extractTenantId(xClientId, authentication, request);
        boolean esAdmin = AdminAuthorityEvaluator.isAdmin(authentication);
        FileResponseDTO response = fileStorageService.getFileMetadata(id, tenantId, usuarioId, esAdmin);

        return ResponseEntity
                .ok(ApiResponse.success(response, "COF-OPER-000", "Metadatos del archivo consultados exitosamente."));
    }

    @GetMapping("/{id}/presigned-url")
    @Operation(summary = "Generar URL prefirmada", description = "Genera una URL temporal firmada para descargar archivos privados de R2.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<PresignedUrlResponseDTO>> getPresignedUrl(
            @PathVariable("id") UUID id,
            @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String usuarioId = extractUserId(authentication);
        String tenantId = extractTenantId(xClientId, authentication, request);
        String clientIp = extractClientIp(request);
        boolean esAdmin = AdminAuthorityEvaluator.isAdmin(authentication);

        PresignedUrlResponseDTO response = fileStorageService.generatePresignedDownloadUrl(id, tenantId, usuarioId,
                clientIp, esAdmin);

        return ResponseEntity.ok(ApiResponse.success(response, FileErrorCode.SUCCESS_DOWNLOAD_PRESIGNED.getCodError(),
                FileErrorCode.SUCCESS_DOWNLOAD_PRESIGNED.getDefaultMessage()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar archivo", description = "Elimina un archivo de forma lógica (soft-delete) o física permanente.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<Void>> deleteFile(
            @PathVariable("id") UUID id,
            @RequestParam(name = "permanent", defaultValue = "false") boolean permanent,
            @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String usuarioId = extractUserId(authentication);
        String tenantId = extractTenantId(xClientId, authentication, request);
        String clientIp = extractClientIp(request);
        boolean esAdmin = AdminAuthorityEvaluator.isAdmin(authentication);

        fileStorageService.deleteFile(id, permanent, tenantId, usuarioId, clientIp, esAdmin);

        return ResponseEntity.ok(ApiResponse.success(null, FileErrorCode.SUCCESS_DELETE.getCodError(),
                FileErrorCode.SUCCESS_DELETE.getDefaultMessage()));
    }

    @GetMapping("/public/{id}")
    @Operation(summary = "Descarga de archivo público", description = "Sirve directamente un archivo marcado como público con caché HTTP y cabeceras de seguridad.")
    public ResponseEntity<byte[]> downloadPublicFile(@PathVariable("id") UUID id) {
        FileDownloadDTO fileDownload = fileStorageService.downloadPublicFileWithMetadata(id);
        String rawMime = fileDownload.mimeType() != null ? fileDownload.mimeType().trim().toLowerCase() : "";
        boolean isSvgLegacy = rawMime.contains("svg");

        MediaType mediaType = MediaType.APPLICATION_OCTET_STREAM;
        if (!isSvgLegacy && !rawMime.isBlank()) {
            try {
                mediaType = MediaType.parseMediaType(rawMime);
            } catch (IllegalArgumentException ignored) {
                mediaType = MediaType.APPLICATION_OCTET_STREAM;
            }
        }

        String disposition = isSvgLegacy ? "attachment" : "inline";

        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CACHE_CONTROL, "public, max-age=86400")
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "sandbox; default-src 'none'")
                .body(fileDownload.content());
    }

    private String extractUserId(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            String sub = jwt.getClaimAsString("sub");
            if (sub != null && !sub.isBlank()) {
                return sub;
            }
            String userId = jwt.getClaimAsString("user_id");
            if (userId != null && !userId.isBlank()) {
                return userId;
            }
            String username = jwt.getClaimAsString("username");
            if (username != null && !username.isBlank()) {
                return username;
            }
        }
        return authentication != null ? authentication.getName() : "ANONYMOUS";
    }

    private String extractTenantId(String headerClientId, Authentication authentication, HttpServletRequest request) {
        return TenantSecurityUtils.extractTenantId(headerClientId, authentication, request);
    }

    private String extractClientIp(HttpServletRequest request) {
        if (request == null) {
            return "127.0.0.1";
        }
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
