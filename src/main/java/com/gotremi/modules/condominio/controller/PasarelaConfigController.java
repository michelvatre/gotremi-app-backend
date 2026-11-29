package com.gotremi.modules.condominio.controller;

import com.gotremi.core.response.ApiResponse;
import com.gotremi.core.response.ErrorNotificationResponse;
import com.gotremi.modules.condominio.dto.*;
import com.gotremi.modules.condominio.exception.CondominioErrorCode;
import com.gotremi.modules.condominio.exception.CondominioException;
import com.gotremi.modules.condominio.service.PasarelaPagoService;
import com.gotremi.modules.condominio.util.TenantSecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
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

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/v1/condominio/admin/pasarelas")
@RequiredArgsConstructor
@Tag(name = "Pasarelas de Pago Admin", description = "Administración multi-tenant, ciclo de vida REST, default gateway y credenciales seguras de pasarelas de pago")
public class PasarelaConfigController {

    private final PasarelaPagoService pasarelaPagoService;

    @GetMapping
    @PreAuthorize("hasAuthority('admin_pasarela:read')")
    @Operation(summary = "Listar configuraciones de pasarela con paginación", description = "Permite consultar las pasarelas configuradas para el condominio con filtros por proveedor y estado activo.", security = @SecurityRequirement(name = "BearerAuth"))
    @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Listado de pasarelas obtenido"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Parámetros de paginación inválidos", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
    })
    public ResponseEntity<ApiResponse<Page<PasarelaConfigDTO>>> listarConfiguraciones(
            @RequestParam(name = "proveedor", required = false) String proveedor,
            @RequestParam(name = "activo", required = false) Boolean activo,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "sortBy", defaultValue = "updatedAt") String sortBy,
            @RequestParam(name = "direction", defaultValue = "DESC") String direction,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        if (page < 0 || size < 1 || size > 100) {
            throw new CondominioException(CondominioErrorCode.ERR_GENR_PAGINACION_INVALIDA);
        }

        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        Sort sort = "ASC".equalsIgnoreCase(direction) ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(page, size, sort);

        Page<PasarelaConfigDTO> resultado = pasarelaPagoService.listarConfiguraciones(tenantId, proveedor, activo, pageable);

        return ResponseEntity.ok(ApiResponse.success(
                resultado,
                CondominioErrorCode.SUCCESS_PAGO.getCodError(),
                "Listado de pasarelas de pago obtenido exitosamente."));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('admin_pasarela:read')")
    @Operation(summary = "Consultar pasarela por ID", description = "Recupera la configuración de una pasarela específica con credenciales enmascaradas (Zero-Leakage).", security = @SecurityRequirement(name = "BearerAuth"))
    @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Configuración obtenida"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Pasarela no encontrada", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
    })
    public ResponseEntity<ApiResponse<PasarelaConfigDTO>> obtenerPorId(
            @PathVariable UUID id,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        PasarelaConfigDTO config = pasarelaPagoService.obtenerConfiguracionPorId(id, tenantId);

        return ResponseEntity.ok(ApiResponse.success(
                config,
                CondominioErrorCode.SUCCESS_PAGO.getCodError(),
                CondominioErrorCode.SUCCESS_PAGO.getDefaultMessage()));
    }

    @GetMapping("/predeterminada")
    @PreAuthorize("hasAuthority('admin_pasarela:read')")
    @Operation(summary = "Consultar pasarela predeterminada activa", description = "Devuelve la pasarela configurada actualmente como predeterminada (principal) para el condominio.", security = @SecurityRequirement(name = "BearerAuth"))
    @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Pasarela predeterminada obtenida"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "No hay pasarela predeterminada activa", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
    })
    public ResponseEntity<ApiResponse<PasarelaConfigDTO>> obtenerPredeterminada(
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        PasarelaConfigDTO config = pasarelaPagoService.obtenerPasarelaPredeterminada(tenantId);

        return ResponseEntity.ok(ApiResponse.success(
                config,
                CondominioErrorCode.SUCCESS_PAGO.getCodError(),
                "Pasarela de pago predeterminada obtenida exitosamente."));
    }

    @GetMapping("/proveedores-disponibles")
    @PreAuthorize("hasAuthority('admin_pasarela:read')")
    @Operation(summary = "Listar catálogo de proveedores disponibles", description = "Devuelve los proveedores soportados por la plataforma indicando si ya están configurados para el condominio.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<List<ProveedorPasarelaInfoDTO>>> listarProveedoresDisponibles(
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        List<ProveedorPasarelaInfoDTO> proveedores = pasarelaPagoService.listarProveedoresDisponibles(tenantId);

        return ResponseEntity.ok(ApiResponse.success(
                proveedores,
                CondominioErrorCode.SUCCESS_PAGO.getCodError(),
                "Catálogo de proveedores de pasarela obtenido con éxito."));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('admin_pasarela:create')")
    @Operation(summary = "Crear nueva configuración de pasarela", description = "Da de alta las credenciales de un proveedor para el condominio. Si es la primera pasarela, se marca como predeterminada automáticamente.", security = @SecurityRequirement(name = "BearerAuth"))
    @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "Pasarela creada exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos o proveedor inválido", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Ya existe configuración para ese proveedor", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
    })
    public ResponseEntity<ApiResponse<PasarelaConfigDTO>> crearConfiguracion(
            @Valid @RequestBody PasarelaConfigCreateDTO requestDTO,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

        PasarelaConfigDTO creada = pasarelaPagoService.crearConfiguracion(requestDTO, tenantId, usuarioId);

        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.created(
                creada,
                CondominioErrorCode.SUCCESS_PAGO.getCodError(),
                "Configuración de pasarela creada exitosamente."));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('admin_pasarela:update')")
    @Operation(summary = "Actualizar configuración de pasarela", description = "Actualiza parámetros o credenciales de una pasarela existente. Si no se envían tokens o se envían con asteriscos, se preservan los valores previamente encriptados.", security = @SecurityRequirement(name = "BearerAuth"))
    @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Configuración actualizada"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Datos inválidos", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Pasarela no encontrada", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
    })
    public ResponseEntity<ApiResponse<PasarelaConfigDTO>> actualizarConfiguracion(
            @PathVariable UUID id,
            @Valid @RequestBody PasarelaConfigUpdateDTO requestDTO,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

        PasarelaConfigDTO actualizada = pasarelaPagoService.actualizarConfiguracion(id, requestDTO, tenantId, usuarioId);

        return ResponseEntity.ok(ApiResponse.success(
                actualizada,
                CondominioErrorCode.SUCCESS_PAGO.getCodError(),
                "Configuración de pasarela de pago actualizada exitosamente."));
    }

    @PatchMapping("/{id}/marcar-default")
    @PreAuthorize("hasAuthority('admin_pasarela:update')")
    @Operation(summary = "Establecer como pasarela predeterminada", description = "Fija la pasarela seleccionada como la principal para todos los cobros del condominio, desmarcando cualquier otra.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<Void>> marcarComoPredeterminada(
            @PathVariable UUID id,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

        pasarelaPagoService.marcarComoPredeterminada(id, tenantId, usuarioId);

        return ResponseEntity.ok(ApiResponse.success(
                null,
                CondominioErrorCode.SUCCESS_PAGO.getCodError(),
                "Pasarela establecida como predeterminada exitosamente."));
    }

    @PatchMapping("/{id}/ambiente")
    @PreAuthorize("hasAuthority('admin_pasarela:update')")
    @Operation(summary = "Alternar entorno Sandbox / Producción",
            description = "Cambia el modo activo de la pasarela entre Sandbox (true) y Producción (false) sin alterar ni requerir reingresar las credenciales.",
            security = @SecurityRequirement(name = "BearerAuth"))
    @io.swagger.v3.oas.annotations.responses.ApiResponses(value = {
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Entorno cambiado exitosamente"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Credenciales del entorno destino no configuradas", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Pasarela no encontrada", content = @Content(schema = @Schema(implementation = ErrorNotificationResponse.class)))
    })
    public ResponseEntity<ApiResponse<PasarelaConfigDTO>> cambiarAmbiente(
            @PathVariable UUID id,
            @RequestParam boolean modoPruebas,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

        PasarelaConfigDTO actualizada = pasarelaPagoService.cambiarAmbiente(id, modoPruebas, tenantId, usuarioId);

        return ResponseEntity.ok(ApiResponse.success(
                actualizada,
                CondominioErrorCode.SUCCESS_PAGO.getCodError(),
                modoPruebas ? "Pasarela cambiada a entorno Sandbox (Pruebas) exitosamente."
                        : "Pasarela cambiada a entorno Producción exitosamente."));
    }

    @PatchMapping("/{id}/estado")
    @PreAuthorize("hasAuthority('admin_pasarela:update')")
    @Operation(summary = "Habilitar o deshabilitar pasarela", description = "Permite activar o suspender temporalmente el procesamiento de cobros con esta pasarela.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<Void>> cambiarEstado(
            @PathVariable UUID id,
            @RequestParam boolean activo,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

        pasarelaPagoService.cambiarEstado(id, activo, tenantId, usuarioId);

        return ResponseEntity.ok(ApiResponse.success(
                null,
                CondominioErrorCode.SUCCESS_PAGO.getCodError(),
                activo ? "Pasarela activada exitosamente." : "Pasarela desactivada exitosamente."));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('admin_pasarela:delete')")
    @Operation(summary = "Dar de baja o eliminar configuración de pasarela", description = "Por defecto realiza baja lógica (activo=false). Si permanente=true, borra físicamente el registro.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<Void>> eliminarConfiguracion(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "false") boolean permanente,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        UUID usuarioId = TenantSecurityUtils.extractUserId(authentication);

        pasarelaPagoService.eliminarConfiguracion(id, permanente, tenantId, usuarioId);

        return ResponseEntity.ok(ApiResponse.success(
                null,
                CondominioErrorCode.SUCCESS_PAGO.getCodError(),
                permanente ? "Configuración de pasarela eliminada permanentemente."
                        : "Configuración de pasarela dada de baja lógicamente."));
    }

    @PostMapping("/test-conexion")
    @PreAuthorize("hasAuthority('admin_pasarela_test:read')")
    @Operation(summary = "Probar conectividad y estado de la pasarela", description = "Verifica que existan credenciales activas y válidas para el procesamiento de pagos en el entorno indicado o activo.", security = @SecurityRequirement(name = "BearerAuth"))
    public ResponseEntity<ApiResponse<Map<String, Object>>> testConexion(
            @RequestParam(name = "proveedor", defaultValue = "MERCADO_PAGO") String proveedor,
            @RequestParam(name = "ambiente", required = false) String ambiente,
            @Parameter(description = "Tenant ID") @RequestHeader(value = "x-client-id", required = false) String xClientId,
            Authentication authentication,
            HttpServletRequest request) {

        String tenantId = TenantSecurityUtils.extractTenantId(xClientId, authentication, request);
        boolean conectada = pasarelaPagoService.testConexion(tenantId, proveedor, ambiente);

        return ResponseEntity.ok(ApiResponse.success(
                Map.of("proveedor", proveedor, "ambiente", ambiente != null ? ambiente.toUpperCase() : "ACTIVO", "activo", conectada, "estado",
                        conectada ? "CONECTADO" : "NO_CONFIGURADO"),
                CondominioErrorCode.SUCCESS_PAGO.getCodError(),
                conectada ? "Conexión con pasarela verificada con éxito."
                        : "La pasarela no cuenta con credenciales configuradas para el entorno solicitado o se encuentra inactiva."));
    }
}
