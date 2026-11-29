package com.gotremi.core.security.crypto;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AesGcmCryptoConverterTest {

    private AesGcmCryptoConverter converter;

    @BeforeEach
    void setUp() {
        converter = new AesGcmCryptoConverter();
        converter.setConfiguredSecretKey("test-master-key-32-bytes-gotremi-!");
    }

    @Test
    @DisplayName("Debe cifrar y descifrar un texto plano recuperando el valor original")
    void testCifrarYDescifrarExitosamente() {
        String tokenOriginal = "APP_USR-1234567890123456-071810-abcdef0123456789-999888";

        String dbValue = converter.convertToDatabaseColumn(tokenOriginal);

        assertNotNull(dbValue);
        assertTrue(dbValue.startsWith("enc:gcm:"), "El valor en BD debe tener prefijo enc:gcm:");
        assertNotEquals(tokenOriginal, dbValue, "El valor cifrado no debe coincidir con el texto plano");

        String entidadRecuperada = converter.convertToEntityAttribute(dbValue);
        assertEquals(tokenOriginal, entidadRecuperada, "El descifrado debe recuperar el texto plano exacto");
    }

    @Test
    @DisplayName("El mismo texto plano cifrado dos veces debe generar ciphertexts distintos por el IV aleatorio")
    void testIvAleatorioGeneraDiferentesCiphertexts() {
        String secret = "whsec_super_secret_webhook_signature";

        String cipher1 = converter.convertToDatabaseColumn(secret);
        String cipher2 = converter.convertToDatabaseColumn(secret);

        assertNotNull(cipher1);
        assertNotNull(cipher2);
        assertNotEquals(cipher1, cipher2, "Cada operación de cifrado debe usar un IV único de 12 bytes");

        assertEquals(secret, converter.convertToEntityAttribute(cipher1));
        assertEquals(secret, converter.convertToEntityAttribute(cipher2));
    }

    @Test
    @DisplayName("Debe mantener retrocompatibilidad devolviendo texto plano si el dato en BD no tiene prefijo enc:gcm:")
    void testRetrocompatibilidadTextoPlano() {
        String legacyToken = "TEST-legacy-unencrypted-token-123";

        String resultado = converter.convertToEntityAttribute(legacyToken);

        assertEquals(legacyToken, resultado, "Los registros históricos sin cifrar deben leerse directamente");
    }

    @Test
    @DisplayName("Debe manejar nulos y vacíos sin generar excepciones")
    void testNulosYVacios() {
        assertNull(converter.convertToDatabaseColumn(null));
        assertNull(converter.convertToDatabaseColumn(""));
        assertNull(converter.convertToDatabaseColumn("   "));

        assertNull(converter.convertToEntityAttribute(null));
        assertNull(converter.convertToEntityAttribute(""));
    }
}
