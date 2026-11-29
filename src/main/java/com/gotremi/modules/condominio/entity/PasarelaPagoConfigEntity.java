package com.gotremi.modules.condominio.entity;

import com.gotremi.core.security.crypto.AesGcmCryptoConverter;
import com.gotremi.modules.condominio.enums.ModoCobroComision;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "pasarelas_pago_config",
        schema = "condominio",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_pasarela_tenant_proveedor", columnNames = {"tenant_id", "proveedor"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PasarelaPagoConfigEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 100)
    private String tenantId;

    @Column(name = "proveedor", nullable = false, length = 30)
    @Builder.Default
    private String proveedor = "MERCADO_PAGO";

    // Columnas legacy (mantenidas para retrocompatibilidad con registros existentes)
    @Column(name = "public_key", length = 500)
    private String publicKey;

    @Convert(converter = AesGcmCryptoConverter.class)
    @Column(name = "access_token", length = 500)
    private String accessToken;

    @Convert(converter = AesGcmCryptoConverter.class)
    @Column(name = "webhook_secret", length = 500)
    private String webhookSecret;

    // --- CREDENCIALES SANDBOX (PRUEBAS) ---
    @Column(name = "sandbox_public_key", length = 500)
    private String sandboxPublicKey;

    @Convert(converter = AesGcmCryptoConverter.class)
    @Column(name = "sandbox_access_token", length = 500)
    private String sandboxAccessToken;

    @Convert(converter = AesGcmCryptoConverter.class)
    @Column(name = "sandbox_webhook_secret", length = 500)
    private String sandboxWebhookSecret;

    // --- CREDENCIALES PRODUCCIÓN ---
    @Column(name = "prod_public_key", length = 500)
    private String prodPublicKey;

    @Convert(converter = AesGcmCryptoConverter.class)
    @Column(name = "prod_access_token", length = 500)
    private String prodAccessToken;

    @Convert(converter = AesGcmCryptoConverter.class)
    @Column(name = "prod_webhook_secret", length = 500)
    private String prodWebhookSecret;

    @Column(name = "moneda", nullable = false, length = 3)
    @Builder.Default
    private String moneda = "MXN";

    @Column(name = "modo_pruebas", nullable = false)
    @Builder.Default
    private Boolean modoPruebas = true;

    @Column(name = "es_predeterminada", nullable = false)
    @Builder.Default
    private Boolean esPredeterminada = false;

    @Column(name = "activo", nullable = false)
    @Builder.Default
    private Boolean activo = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "modo_cobro_comision", nullable = false, length = 30)
    @Builder.Default
    private ModoCobroComision modoCobroComision = ModoCobroComision.ABSORBE_CONDOMINIO;

    @Column(name = "comision_porcentaje", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal comisionPorcentaje = new BigDecimal("3.49");

    @Column(name = "comision_fija", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal comisionFija = new BigDecimal("4.00");

    @Column(name = "comision_iva_porcentaje", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal comisionIvaPorcentaje = new BigDecimal("16.00");

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "updated_by")
    private UUID updatedBy;

    // ========================================================================
    // MÉTODOS DE NEGOCIO Y RESOLUCIÓN EFECTIVA DE CREDENCIALES
    // ========================================================================

    /**
     * Retorna la clave pública activa según el modo (Sandbox o Producción).
     * Mantiene retrocompatibilidad con registros legacy.
     */
    public String getEffectivePublicKey() {
        if (Boolean.TRUE.equals(modoPruebas)) {
            return (sandboxPublicKey != null && !sandboxPublicKey.isBlank()) ? sandboxPublicKey : publicKey;
        } else {
            return (prodPublicKey != null && !prodPublicKey.isBlank()) ? prodPublicKey : publicKey;
        }
    }

    /**
     * Retorna el token de acceso activo según el modo (Sandbox o Producción).
     * Mantiene retrocompatibilidad con registros legacy.
     */
    public String getEffectiveAccessToken() {
        if (Boolean.TRUE.equals(modoPruebas)) {
            return (sandboxAccessToken != null && !sandboxAccessToken.isBlank()) ? sandboxAccessToken : accessToken;
        } else {
            return (prodAccessToken != null && !prodAccessToken.isBlank()) ? prodAccessToken : accessToken;
        }
    }

    /**
     * Retorna el webhook secret activo según el modo (Sandbox o Producción).
     */
    public String getEffectiveWebhookSecret() {
        if (Boolean.TRUE.equals(modoPruebas)) {
            return (sandboxWebhookSecret != null && !sandboxWebhookSecret.isBlank()) ? sandboxWebhookSecret : webhookSecret;
        } else {
            return (prodWebhookSecret != null && !prodWebhookSecret.isBlank()) ? prodWebhookSecret : webhookSecret;
        }
    }

    public boolean isSandboxConfigurado() {
        String token = (sandboxAccessToken != null && !sandboxAccessToken.isBlank()) ? sandboxAccessToken : accessToken;
        return token != null && !token.isBlank();
    }

    public boolean isProdConfigurado() {
        return prodAccessToken != null && !prodAccessToken.isBlank();
    }

    // Sobreescrituras de conveniencia para consumidores existentes (ej. PagoServiceImpl)
    public String getPublicKey() {
        return getEffectivePublicKey();
    }

    public String getAccessToken() {
        return getEffectiveAccessToken();
    }

    public String getWebhookSecret() {
        return getEffectiveWebhookSecret();
    }
}

