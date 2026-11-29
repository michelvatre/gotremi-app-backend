package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.ModoCobroComision;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Detalle y estado de la configuración de una pasarela de pago para el condominio con soporte dual Sandbox / Producción")
public class PasarelaConfigDTO {

    @Schema(description = "Identificador único de la configuración", example = "a72d54e1-231a-4c91-9e7b-118cf94c399b")
    private UUID id;

    @NotBlank(message = "El proveedor es obligatorio (ej. MERCADO_PAGO, STRIPE, OPENPAY)")
    @Size(max = 30, message = "El proveedor no debe exceder 30 caracteres")
    @Builder.Default
    @Schema(description = "Código del proveedor de la pasarela", example = "MERCADO_PAGO")
    private String proveedor = "MERCADO_PAGO";

    // ========================================================================
    // CREDENCIALES EFECTIVAS / ACTIVAS (SEGÚN MODO_PRUEBAS)
    // ========================================================================

    @Schema(description = "Clave pública activa (según si opera en Sandbox o Producción)", example = "APP_USR-6f8190c1-xxxx-40e1-bbbb-b952f416c123")
    private String publicKey;

    @Schema(description = "Token de acceso activo enmascarado por seguridad (Zero-Leakage)", example = "APP_USR-****-****-c123")
    private String accessToken;

    @Schema(description = "Indica si el entorno activo cuenta con un token de acceso configurado", example = "true")
    @Builder.Default
    private Boolean hasAccessToken = true;

    @Schema(description = "Secreto de webhook activo enmascarado por seguridad", example = "whsec_****-****-789a")
    private String webhookSecret;

    @Schema(description = "Indica si el entorno activo cuenta con secreto de webhook configurado", example = "false")
    @Builder.Default
    private Boolean hasWebhookSecret = false;

    // ========================================================================
    // PERFIL DE PRUEBAS / SANDBOX
    // ========================================================================

    @Schema(description = "Clave pública del entorno de pruebas (Sandbox)", example = "TEST-6f8190c1-xxxx-40e1-bbbb-b952f416c123")
    private String sandboxPublicKey;

    @Schema(description = "Token de acceso de Sandbox enmascarado por seguridad (Zero-Leakage)", example = "TEST-****-****-c123")
    private String sandboxAccessToken;

    @Schema(description = "Indica si se encuentra configurado un token de acceso para Sandbox", example = "true")
    @Builder.Default
    private Boolean hasSandboxAccessToken = false;

    @Schema(description = "Secreto de webhook de Sandbox enmascarado", example = "whsec_****-****-sandbox")
    private String sandboxWebhookSecret;

    @Schema(description = "Indica si se encuentra configurado un secreto de webhook para Sandbox", example = "false")
    @Builder.Default
    private Boolean hasSandboxWebhookSecret = false;

    @Schema(description = "Indica si el perfil de Sandbox cuenta con credenciales completas para operar", example = "true")
    @Builder.Default
    private Boolean sandboxConfigurado = false;

    // ========================================================================
    // PERFIL DE PRODUCCIÓN
    // ========================================================================

    @Schema(description = "Clave pública del entorno de Producción", example = "APP_USR-prod-xxxx-40e1-bbbb-b952f416c123")
    private String prodPublicKey;

    @Schema(description = "Token de acceso de Producción enmascarado por seguridad (Zero-Leakage)", example = "APP_USR-****-****-prod")
    private String prodAccessToken;

    @Schema(description = "Indica si se encuentra configurado un token de acceso para Producción", example = "false")
    @Builder.Default
    private Boolean hasProdAccessToken = false;

    @Schema(description = "Secreto de webhook de Producción enmascarado", example = "whsec_****-****-prod")
    private String prodWebhookSecret;

    @Schema(description = "Indica si se encuentra configurado un secreto de webhook para Producción", example = "false")
    @Builder.Default
    private Boolean hasProdWebhookSecret = false;

    @Schema(description = "Indica si el perfil de Producción cuenta con credenciales completas para operar", example = "false")
    @Builder.Default
    private Boolean prodConfigurado = false;

    // ========================================================================
    // CONFIGURACIÓN GENERAL Y ESTADO
    // ========================================================================

    @NotBlank(message = "El código de moneda es obligatorio (ej. MXN)")
    @Pattern(regexp = "^[A-Z]{3}$", message = "La moneda debe ser un código ISO de 3 letras mayúsculas (ej. MXN)")
    @Builder.Default
    @Schema(description = "Código ISO de moneda para cobros", example = "MXN")
    private String moneda = "MXN";

    @Builder.Default
    @Schema(description = "Indica el entorno activo: true = Sandbox (Pruebas), false = Producción en vivo", example = "true")
    private Boolean modoPruebas = true;

    @Builder.Default
    @Schema(description = "Indica si es la pasarela principal activa por defecto para el condominio", example = "true")
    private Boolean esPredeterminada = false;

    @Builder.Default
    @Schema(description = "Indica si la pasarela está habilitada para procesar pagos", example = "true")
    private Boolean activo = true;

    // ========================================================================
    // POLÍTICA DE COMISIONES DE PASARELA
    // ========================================================================

    @Builder.Default
    @Schema(description = "Modalidad de cobro de comisión: ABSORBE_CONDOMINIO (el condominio asume el costo) o TRASLADA_RESIDENTE (se desglosa y cobra al residente en la pasarela)", example = "ABSORBE_CONDOMINIO")
    private ModoCobroComision modoCobroComision = ModoCobroComision.ABSORBE_CONDOMINIO;

    @Builder.Default
    @Schema(description = "Porcentaje de comisión cobrado por la pasarela (ej. 3.49 para 3.49%)", example = "3.49")
    private BigDecimal comisionPorcentaje = new BigDecimal("3.49");

    @Builder.Default
    @Schema(description = "Cuota fija por transacción cobrada por la pasarela en moneda local", example = "4.00")
    private BigDecimal comisionFija = new BigDecimal("4.00");

    @Builder.Default
    @Schema(description = "Porcentaje de IVA aplicable sobre la comisión de pasarela (ej. 16.00 para 16%)", example = "16.00")
    private BigDecimal comisionIvaPorcentaje = new BigDecimal("16.00");

    @Schema(description = "Fecha de última modificación de credenciales o configuración")
    private OffsetDateTime updatedAt;
}
