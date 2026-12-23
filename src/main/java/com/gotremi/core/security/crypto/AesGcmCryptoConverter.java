package com.gotremi.core.security.crypto;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Conversor JPA para Cifrado en Reposo (Encryption at Rest) de credenciales y secretos.
 * Utiliza el estándar de la industria AES-256-GCM (Galois/Counter Mode) con un Vector de Inicialización (IV)
 * aleatorio criptográficamente seguro de 12 bytes por cada registro y tag de autenticación de 128 bits.
 *
 * Incluye prefijo de versión 'enc:gcm:' y tolerancia a texto plano previo para migraciones sin fricción.
 */
@Slf4j
@Component
@Converter(autoApply = false)
public class AesGcmCryptoConverter implements AttributeConverter<String, String> {

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int GCM_IV_LENGTH_BYTES = 12;
    private static final int GCM_TAG_LENGTH_BITS = 128;
    private static final String PREFIX = "enc:gcm:";
    private static final String DEFAULT_SECRET = "gotremi-master-secret-key-32b!";

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final AtomicReference<SecretKey> CACHED_SECRET_KEY = new AtomicReference<>();

    public AesGcmCryptoConverter() {
        if (CACHED_SECRET_KEY.get() == null) {
            String envSecret = System.getenv("CRYPTO_SECRET_KEY");
            initKey(envSecret != null && !envSecret.isBlank() ? envSecret : DEFAULT_SECRET);
        }
    }

    @Value("${app.security.crypto.secret-key:" + DEFAULT_SECRET + "}")
    public void setConfiguredSecretKey(String key) {
        if (key != null && !key.isBlank()) {
            initKey(key);
        }
    }

    public static synchronized void initKey(String keyString) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] keyBytes = sha.digest(keyString.getBytes(StandardCharsets.UTF_8));
            CACHED_SECRET_KEY.set(new SecretKeySpec(keyBytes, "AES"));
        } catch (Exception e) {
            log.error("Error al inicializar clave de cifrado AES-256-GCM: {}", e.getMessage());
            throw new IllegalStateException("No se pudo inicializar el motor criptográfico AES-GCM", e);
        }
    }

    @Override
    public String convertToDatabaseColumn(String attribute) {
        if (attribute == null || attribute.isBlank()) {
            return null;
        }

        // Si ya está cifrado con el prefijo, no re-cifrar
        if (attribute.startsWith(PREFIX)) {
            return attribute;
        }

        try {
            byte[] iv = new byte[GCM_IV_LENGTH_BYTES];
            SECURE_RANDOM.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            GCMParameterSpec parameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv);
            cipher.init(Cipher.ENCRYPT_MODE, CACHED_SECRET_KEY.get(), parameterSpec);

            byte[] cipherText = cipher.doFinal(attribute.getBytes(StandardCharsets.UTF_8));

            ByteBuffer byteBuffer = ByteBuffer.allocate(iv.length + cipherText.length);
            byteBuffer.put(iv);
            byteBuffer.put(cipherText);

            return PREFIX + Base64.getEncoder().encodeToString(byteBuffer.array());
        } catch (Exception e) {
            log.error("Error al cifrar atributo en base de datos: {}", e.getMessage());
            throw new IllegalStateException("Error criptográfico al persistir secreto en base de datos", e);
        }
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isBlank()) {
            return null;
        }

        // Si no tiene el prefijo de cifrado, es un registro histórico en texto plano (retrocompatibilidad)
        if (!dbData.startsWith(PREFIX)) {
            return dbData;
        }

        try {
            String base64Data = dbData.substring(PREFIX.length());
            byte[] decoded = Base64.getDecoder().decode(base64Data);

            if (decoded.length < GCM_IV_LENGTH_BYTES) {
                log.warn("Payload cifrado inválido o corrupto en base de datos");
                return dbData;
            }

            ByteBuffer byteBuffer = ByteBuffer.wrap(decoded);
            byte[] iv = new byte[GCM_IV_LENGTH_BYTES];
            byteBuffer.get(iv);

            byte[] cipherText = new byte[byteBuffer.remaining()];
            byteBuffer.get(cipherText);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            GCMParameterSpec parameterSpec = new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv);
            cipher.init(Cipher.DECRYPT_MODE, CACHED_SECRET_KEY.get(), parameterSpec);

            byte[] plainTextBytes = cipher.doFinal(cipherText);
            return new String(plainTextBytes, StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.error("Error al descifrar secreto de base de datos: {}", e.getMessage());
            // Si falla el descifrado (por clave rotada o dato corrupto), no propagar excepción incontrolada
            return null;
        }
    }
}
