package com.gotremi.modules.condominio.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MercadoPagoSecurityValidatorTest {

    private final String webhookSecret = "test_webhook_secret_key_12345";
    private final String dataId = "123456789";
    private final String requestId = "req-uuid-abc-123";

    @Test
    @DisplayName("Debe validar exitosamente una firma HMAC-SHA256 legítima y vigente")
    void testValidarFirmaLegitima() throws Exception {
        long now = Instant.now().getEpochSecond();
        String manifest = "id:" + dataId + ";request-id:" + requestId + ";ts:" + now + ";";

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String hashHex = HexFormat.of().formatHex(mac.doFinal(manifest.getBytes(StandardCharsets.UTF_8)));

        String xSignature = "ts=" + now + ",v1=" + hashHex;

        boolean valida = MercadoPagoSecurityValidator.validarFirma(xSignature, requestId, dataId, webhookSecret);
        assertTrue(valida, "La firma HMAC legítima debe ser aceptada");
    }

    @Test
    @DisplayName("Debe rechazar una firma alterada o falsa")
    void testRechazarFirmaFalsa() {
        long now = Instant.now().getEpochSecond();
        String xSignature = "ts=" + now + ",v1=00112233445566778899aabbccddeeff";

        boolean valida = MercadoPagoSecurityValidator.validarFirma(xSignature, requestId, dataId, webhookSecret);
        assertFalse(valida, "Una firma manipulada o falsa debe ser rechazada");
    }

    @Test
    @DisplayName("Debe rechazar un webhook expirado (mitigación de Replay Attack > 5 minutos)")
    void testRechazarFirmaExpiradaReplayAttack() throws Exception {
        long diezMinutosAtras = Instant.now().getEpochSecond() - 600;
        String manifest = "id:" + dataId + ";request-id:" + requestId + ";ts:" + diezMinutosAtras + ";";

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String hashHex = HexFormat.of().formatHex(mac.doFinal(manifest.getBytes(StandardCharsets.UTF_8)));

        String xSignature = "ts=" + diezMinutosAtras + ",v1=" + hashHex;

        boolean valida = MercadoPagoSecurityValidator.validarFirma(xSignature, requestId, dataId, webhookSecret);
        assertFalse(valida, "Un webhook con más de 5 minutos debe ser rechazado por prevención de repetición");
    }

    @Test
    @DisplayName("Fail-closed: debe rechazar cuando webhookSecret es nulo o vacío")
    void testRechazarCuandoWebhookSecretAusente() {
        long now = Instant.now().getEpochSecond();
        String xSignature = "ts=" + now + ",v1=00112233445566778899aabbccddeeff";

        assertFalse(MercadoPagoSecurityValidator.validarFirma(xSignature, requestId, dataId, null));
        assertFalse(MercadoPagoSecurityValidator.validarFirma(xSignature, requestId, dataId, "   "));
    }

    @Test
    @DisplayName("Fail-closed: debe rechazar cuando faltan cabeceras x-signature o x-request-id")
    void testRechazarCuandoFaltanCabeceras() {
        long now = Instant.now().getEpochSecond();
        String xSignature = "ts=" + now + ",v1=00112233445566778899aabbccddeeff";

        assertFalse(MercadoPagoSecurityValidator.validarFirma(null, requestId, dataId, webhookSecret));
        assertFalse(MercadoPagoSecurityValidator.validarFirma("", requestId, dataId, webhookSecret));
        assertFalse(MercadoPagoSecurityValidator.validarFirma(xSignature, null, dataId, webhookSecret));
        assertFalse(MercadoPagoSecurityValidator.validarFirma(xSignature, "  ", dataId, webhookSecret));
    }
}
