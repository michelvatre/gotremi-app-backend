package com.gotremi.modules.condominio.util;

import lombok.extern.slf4j.Slf4j;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Validador criptográfico de autenticidad e integridad para webhooks/IPN de Mercado Pago.
 * Implementa el estándar oficial HMAC-SHA256 y control de caducidad temporal (anti-replay).
 */
@Slf4j
public final class MercadoPagoSecurityValidator {

    private static final String HMAC_SHA256 = "HmacSHA256";
    private static final Pattern TS_PATTERN = Pattern.compile("ts=([0-9]+)");
    private static final Pattern V1_PATTERN = Pattern.compile("v1=([a-fA-F0-9]+)");
    private static final long MAX_AGE_SECONDS = 300; // 5 minutos de tolerancia para mitigar replay attacks

    private MercadoPagoSecurityValidator() {
        // Utility class
    }

    /**
     * Valida la firma HMAC-SHA256 enviada por Mercado Pago en la cabecera 'x-signature'.
     *
     * @param xSignature    Cabecera 'x-signature' (ej: 'ts=1700000000,v1=6014b27...')
     * @param xRequestId    Cabecera 'x-request-id'
     * @param dataId        Identificador del recurso notificado (ej: ID de pago)
     * @param webhookSecret Clave secreta de firma de webhook del condominio
     * @return true si la firma es auténtica y el timestamp es válido
     */
    public static boolean validarFirma(String xSignature, String xRequestId, String dataId, String webhookSecret) {
        if (webhookSecret == null || webhookSecret.isBlank()) {
            log.error("ALERTA DE SEGURIDAD: webhookSecret no configurado en la pasarela. Rechazando webhook (fail-closed).");
            return false;
        }

        if (xSignature == null || xSignature.isBlank() || xRequestId == null || xRequestId.isBlank() || dataId == null || dataId.isBlank()) {
            log.warn("Faltan parámetros requeridos para validar x-signature de Mercado Pago. xSignature={}, xRequestId={}, dataId={}",
                    xSignature != null, xRequestId != null, dataId != null);
            return false;
        }

        try {
            Matcher tsMatcher = TS_PATTERN.matcher(xSignature);
            Matcher v1Matcher = V1_PATTERN.matcher(xSignature);

            if (!tsMatcher.find() || !v1Matcher.find()) {
                log.warn("Formato inválido en cabecera x-signature: {}", xSignature);
                return false;
            }

            String tsStr = tsMatcher.group(1);
            String v1 = v1Matcher.group(1);

            // Validar ventana de tiempo (prevenir Replay Attack)
            long ts = Long.parseLong(tsStr);
            long now = Instant.now().getEpochSecond();
            if (Math.abs(now - ts) > MAX_AGE_SECONDS) {
                log.warn("Webhook expirado o posible ataque de repetición (Replay Attack). now={}, ts={}, deltaSeconds={}",
                        now, ts, Math.abs(now - ts));
                return false;
            }

            // Construir el manifest oficial de Mercado Pago: id:[data.id];request-id:[x-request-id];ts:[ts];
            String manifest = "id:" + dataId + ";request-id:" + xRequestId + ";ts:" + tsStr + ";";

            Mac mac = Mac.getInstance(HMAC_SHA256);
            SecretKeySpec secretKeySpec = new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256);
            mac.init(secretKeySpec);

            byte[] hmacBytes = mac.doFinal(manifest.getBytes(StandardCharsets.UTF_8));
            String calculatedHex = HexFormat.of().formatHex(hmacBytes);

            // Comparación de tiempo constante (Constant-time comparison) para mitigar timing attacks
            boolean valid = MessageDigest.isEqual(
                    calculatedHex.getBytes(StandardCharsets.UTF_8),
                    v1.toLowerCase().getBytes(StandardCharsets.UTF_8)
            );

            if (!valid) {
                log.warn("Firma criptográfica x-signature de Mercado Pago NO coincide.");
            }

            return valid;
        } catch (Exception e) {
            log.error("Error al verificar firma HMAC-SHA256 de webhook Mercado Pago: {}", e.getMessage());
            return false;
        }
    }
}
