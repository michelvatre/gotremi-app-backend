package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.ModoCobroComision;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Solicitud para dar de alta una nueva pasarela de pago para el condominio con soporte dual de credenciales (Sandbox / Producción)")
public class PasarelaConfigCreateDTO {

    @NotBlank(message = "El proveedor es obligatorio (MERCADO_PAGO, STRIPE, OPENPAY)")
    @Size(max = 30, message = "El proveedor no debe exceder 30 caracteres")
    @Pattern(regexp = "^(MERCADO_PAGO|STRIPE|OPENPAY)$", message = "Proveedor no soportado. Valores permitidos: MERCADO_PAGO, STRIPE, OPENPAY")
    @Schema(description = "Proveedor tecnológico de cobros", example = "MERCADO_PAGO", requiredMode = Schema.RequiredMode.REQUIRED)
    private String proveedor;

    // --- CREDENCIALES DIRECTAS / RETROCOMPATIBLES ---
    @Size(max = 500, message = "La clave pública no debe exceder 500 caracteres")
    @Schema(description = "Clave pública del proveedor asignada al entorno seleccionado en modoPruebas", example = "APP_USR-6f8190c1-xxxx-40e1-bbbb-b952f416c123")
    private String publicKey;

    @Size(max = 500, message = "El token de acceso no debe exceder 500 caracteres")
    @Schema(description = "Token de acceso asignado al entorno seleccionado en modoPruebas", example = "APP_USR-1234567890123456-071810-abcdef0123456789")
    private String accessToken;

    @Size(max = 500, message = "El secreto de webhook no debe exceder 500 caracteres")
    @Schema(description = "Secreto de webhook asignado al entorno seleccionado en modoPruebas", example = "whsec_abcdef1234567890abcdef1234567890")
    private String webhookSecret;

    // --- CREDENCIALES EXPLÍCITAS SANDBOX (PRUEBAS) ---
    @Size(max = 500, message = "La clave pública de Sandbox no debe exceder 500 caracteres")
    @Schema(description = "Clave pública para entorno de pruebas (Sandbox)", example = "TEST-6f8190c1-xxxx-40e1-bbbb-b952f416c123")
    private String sandboxPublicKey;

    @Size(max = 500, message = "El token de acceso de Sandbox no debe exceder 500 caracteres")
    @Schema(description = "Access Token para entorno de pruebas (Sandbox)", example = "TEST-1234567890-abcdef")
    private String sandboxAccessToken;

    @Size(max = 500, message = "El secreto de webhook de Sandbox no debe exceder 500 caracteres")
    @Schema(description = "Secreto de webhook para entorno de pruebas (Sandbox)", example = "whsec_sandbox_12345")
    private String sandboxWebhookSecret;

    // --- CREDENCIALES EXPLÍCITAS PRODUCCIÓN ---
    @Size(max = 500, message = "La clave pública de Producción no debe exceder 500 caracteres")
    @Schema(description = "Clave pública para entorno de producción", example = "APP_USR-prod-6f8190c1-xxxx")
    private String prodPublicKey;

    @Size(max = 500, message = "El token de acceso de Producción no debe exceder 500 caracteres")
    @Schema(description = "Access Token para entorno de producción en vivo", example = "APP_USR-prod-987654321-zyxwvu")
    private String prodAccessToken;

    @Size(max = 500, message = "El secreto de webhook de Producción no debe exceder 500 caracteres")
    @Schema(description = "Secreto de webhook para entorno de producción", example = "whsec_prod_12345")
    private String prodWebhookSecret;

    // --- CONFIGURACIÓN GENERAL ---
    @NotBlank(message = "El código de moneda es obligatorio (ej. MXN)")
    @Pattern(regexp = "^[A-Z]{3}$", message = "La moneda debe ser un código ISO de 3 letras mayúsculas (ej. MXN)")
    @Builder.Default
    @Schema(description = "Moneda por defecto para el procesamiento", example = "MXN")
    private String moneda = "MXN";

    @Builder.Default
    @Schema(description = "Entorno activo inicial: true = Sandbox (Pruebas), false = Producción", example = "true")
    private Boolean modoPruebas = true;

    @Builder.Default
    @Schema(description = "Establecer como la pasarela principal por defecto para cobros del condominio", example = "true")
    private Boolean esPredeterminada = false;

    @Builder.Default
    @Schema(description = "Estado de activación inicial", example = "true")
    private Boolean activo = true;

    // --- POLÍTICA DE COMISIONES DE PASARELA ---
    @Builder.Default
    @Schema(description = "Modalidad de cobro de comisión: ABSORBE_CONDOMINIO o TRASLADA_RESIDENTE", example = "ABSORBE_CONDOMINIO")
    private ModoCobroComision modoCobroComision = ModoCobroComision.ABSORBE_CONDOMINIO;

    @Builder.Default
    @Schema(description = "Porcentaje de comisión que cobra la pasarela (ej. 3.49 para 3.49%)", example = "3.49")
    private BigDecimal comisionPorcentaje = new BigDecimal("3.49");

    @Builder.Default
    @Schema(description = "Cuota fija por transacción cobrada por la pasarela en moneda local", example = "4.00")
    private BigDecimal comisionFija = new BigDecimal("4.00");

    @Builder.Default
    @Schema(description = "Porcentaje de IVA sobre la comisión de pasarela (ej. 16.00 para 16%)", example = "16.00")
    private BigDecimal comisionIvaPorcentaje = new BigDecimal("16.00");
}
