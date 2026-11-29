package com.gotremi.modules.condominio.dto;

import com.gotremi.modules.condominio.enums.ModoCobroComision;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Solicitud para actualizar la configuración de una pasarela existente con soporte granular de credenciales Sandbox y Producción. Los campos sensibles que se envíen vacíos o con asteriscos '****' preservan su valor original en base de datos.")
public class PasarelaConfigUpdateDTO {

    // --- CREDENCIALES DIRECTAS / RETROCOMPATIBLES ---
    @Size(max = 500, message = "La clave pública no debe exceder 500 caracteres")
    @Schema(description = "Nueva clave pública para el entorno activo actual (opcional)", example = "APP_USR-6f8190c1-xxxx-40e1-bbbb-b952f416c123")
    private String publicKey;

    @Size(max = 500, message = "El token de acceso no debe exceder 500 caracteres")
    @Schema(description = "Nuevo Access Token para el entorno activo actual (opcional; si se envía nulo o con '****', se conserva el valor previo)", example = "APP_USR-9876543210-abcdef-new-token")
    private String accessToken;

    @Size(max = 500, message = "El secreto de webhook no debe exceder 500 caracteres")
    @Schema(description = "Nuevo secreto de webhook para el entorno activo actual (opcional; si se envía nulo o con '****', se conserva)", example = "whsec_updated_secret_12345")
    private String webhookSecret;

    // --- CREDENCIALES SANDBOX (PRUEBAS) ---
    @Size(max = 500, message = "La clave pública de Sandbox no debe exceder 500 caracteres")
    @Schema(description = "Nueva clave pública de Sandbox (opcional)", example = "TEST-6f8190c1-xxxx")
    private String sandboxPublicKey;

    @Size(max = 500, message = "El token de acceso de Sandbox no debe exceder 500 caracteres")
    @Schema(description = "Nuevo token de acceso de Sandbox (opcional; si se envía nulo o con '****', se preserva el existente)", example = "TEST-1234567890-abcdef")
    private String sandboxAccessToken;

    @Size(max = 500, message = "El secreto de webhook de Sandbox no debe exceder 500 caracteres")
    @Schema(description = "Nuevo secreto de webhook de Sandbox (opcional)", example = "whsec_sandbox_updated")
    private String sandboxWebhookSecret;

    // --- CREDENCIALES PRODUCCIÓN ---
    @Size(max = 500, message = "La clave pública de Producción no debe exceder 500 caracteres")
    @Schema(description = "Nueva clave pública de Producción (opcional)", example = "APP_USR-prod-6f8190c1-xxxx")
    private String prodPublicKey;

    @Size(max = 500, message = "El token de acceso de Producción no debe exceder 500 caracteres")
    @Schema(description = "Nuevo token de acceso de Producción (opcional; si se envía nulo o con '****', se preserva el existente)", example = "APP_USR-prod-987654321-zyxwvu")
    private String prodAccessToken;

    @Size(max = 500, message = "El secreto de webhook de Producción no debe exceder 500 caracteres")
    @Schema(description = "Nuevo secreto de webhook de Producción (opcional)", example = "whsec_prod_updated")
    private String prodWebhookSecret;

    // --- CONFIGURACIÓN GENERAL ---
    @Pattern(regexp = "^[A-Z]{3}$", message = "La moneda debe ser un código ISO de 3 letras mayúsculas (ej. MXN)")
    @Schema(description = "Código ISO de moneda para cobros", example = "MXN")
    private String moneda;

    @Schema(description = "Alternar entre modo Sandbox (true) o Producción (false). Si se cambia a Producción, valida que existan credenciales productivas configuradas.", example = "false")
    private Boolean modoPruebas;

    @Schema(description = "Establecer como la pasarela principal activa para los cobros", example = "true")
    private Boolean esPredeterminada;

    @Schema(description = "Habilitar o suspender temporalmente el procesamiento de cobros", example = "true")
    private Boolean activo;

    // --- POLÍTICA DE COMISIONES DE PASARELA ---
    @Schema(description = "Modalidad de cobro de comisión: ABSORBE_CONDOMINIO o TRASLADA_RESIDENTE", example = "ABSORBE_CONDOMINIO")
    private ModoCobroComision modoCobroComision;

    @Schema(description = "Porcentaje de comisión que cobra la pasarela (ej. 3.49 para 3.49%)", example = "3.49")
    private BigDecimal comisionPorcentaje;

    @Schema(description = "Cuota fija por transacción cobrada por la pasarela en moneda local", example = "4.00")
    private BigDecimal comisionFija;

    @Schema(description = "Porcentaje de IVA sobre la comisión de pasarela (ej. 16.00 para 16%)", example = "16.00")
    private BigDecimal comisionIvaPorcentaje;
}
