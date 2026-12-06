package com.quickbite.restaurantservice.service;

import com.quickbite.restaurantservice.exception.EncryptionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

import static org.assertj.core.api.Assertions.*;

class EncryptionServiceTest {

    private SecretKey key;
    private EncryptionService encryptionService;

    @BeforeEach
    void setUp() {
        key = generateKey();
        encryptionService = new EncryptionService(key);
    }

    private static SecretKey generateKey() {
        try {
            KeyGenerator keyGenerator = KeyGenerator.getInstance("AES");
            keyGenerator.init(256);
            return keyGenerator.generateKey();
        } catch (NoSuchAlgorithmException exception) {
            throw new RuntimeException(exception);
        }
    }

    @Test
    void shouldEncryptAndDecryptText() {
        String plaintext = "QuickBite order 123";

        String encrypted = encryptionService.encrypt(plaintext);
        String decrypted = encryptionService.decrypt(encrypted);

        assertThat(decrypted).isEqualTo(plaintext);
    }

    @Test
    void shouldEncryptAndDecryptUnicodeText() {
        String plaintext = "Biryani 🍛 — बहुत स्वादिष्ट";

        String encrypted = encryptionService.encrypt(plaintext);
        String decrypted = encryptionService.decrypt(encrypted);

        assertThat(decrypted).isEqualTo(plaintext);
    }

    @Test
    void shouldEncryptAndDecryptLongText() {
        String plaintext = "a".repeat(10_000);

        String encrypted = encryptionService.encrypt(plaintext);

        assertThat(encryptionService.decrypt(encrypted)).isEqualTo(plaintext);
    }

    @Test
    void shouldProduceDifferentCiphertextForRepeatedEncryption() {
        String plaintext = "Sensitive text";

        String first = encryptionService.encrypt(plaintext);
        String second = encryptionService.encrypt(plaintext);

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void shouldProduceBase64Payload() {
        String encrypted = encryptionService.encrypt("test");

        assertThatCode(() -> Base64.getDecoder().decode(encrypted))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldProducePayloadContainingIvTagAndCiphertext() {
        String plaintext = "test";
        String encrypted = encryptionService.encrypt(plaintext);

        byte[] payload = Base64.getDecoder().decode(encrypted);

        // 12-byte IV + 16-byte GCM authentication tag
        assertThat(payload.length).isGreaterThanOrEqualTo(28);
    }

    @Test
    void shouldThrowExceptionWhenEncryptingNullText() {
        assertThatThrownBy(() -> encryptionService.encrypt(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Cannot encrypt an empty value");
    }

    @Test
    void shouldThrowExceptionWhenEncryptingEmptyText() {
        assertThatThrownBy(() -> encryptionService.encrypt(""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Cannot encrypt an empty value");
    }

    @Test
    void shouldThrowExceptionWhenEncryptingBlankText() {
        assertThatThrownBy(() -> encryptionService.encrypt("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Cannot encrypt an empty value");
    }

    @Test
    void shouldThrowExceptionWhenDecryptingNullPayload() {
        assertThatThrownBy(() -> encryptionService.decrypt(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Cannot decrypt an empty payload");
    }

    @Test
    void shouldThrowExceptionWhenDecryptingEmptyPayload() {
        assertThatThrownBy(() -> encryptionService.decrypt(""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Cannot decrypt an empty payload");
    }

    @Test
    void shouldThrowExceptionWhenDecryptingBlankPayload() {
        assertThatThrownBy(() -> encryptionService.decrypt("   "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Cannot decrypt an empty payload");
    }

    @Test
    void shouldThrowExceptionForInvalidBase64Payload() {
        assertThatThrownBy(() -> encryptionService.decrypt("not-valid-base64!"))
                .isInstanceOf(EncryptionException.class)
                .hasMessage("Invalid encrypted payload encoding");
    }

    @Test
    void shouldThrowExceptionForPayloadShorterThanMinimumLength() {
        byte[] shortPayload = new byte[27];

        String encodedPayload = Base64.getEncoder()
                .encodeToString(shortPayload);

        assertThatThrownBy(() -> encryptionService.decrypt(encodedPayload))
                .isInstanceOf(EncryptionException.class)
                .hasMessage("Encrypted payload is malformed or incomplete");
    }

    @Test
    void shouldRejectTamperedCiphertext() {
        String encrypted = encryptionService.encrypt("Sensitive text");

        byte[] payload = Base64.getDecoder().decode(encrypted);
        payload[payload.length - 1] ^= 1;

        String tampered = Base64.getEncoder().encodeToString(payload);

        assertThatThrownBy(() -> encryptionService.decrypt(tampered))
                .isInstanceOf(EncryptionException.class)
                .hasMessageContaining("Authentication failed");
    }

    @Test
    void shouldRejectPayloadWithTamperedIv() {
        String encrypted = encryptionService.encrypt("Sensitive text");

        byte[] payload = Base64.getDecoder().decode(encrypted);
        payload[0] ^= 1;

        String tampered = Base64.getEncoder().encodeToString(payload);

        assertThatThrownBy(() -> encryptionService.decrypt(tampered))
                .isInstanceOf(EncryptionException.class)
                .hasMessageContaining("Authentication failed");
    }

    @Test
    void shouldRejectPayloadEncryptedWithAnotherKey() {
        EncryptionService anotherEncryptionService =
                new EncryptionService(generateKey());

        String encrypted = anotherEncryptionService.encrypt("Sensitive text");

        assertThatThrownBy(() -> encryptionService.decrypt(encrypted))
                .isInstanceOf(EncryptionException.class)
                .hasMessageContaining("Authentication failed");
    }

    @Test
    void shouldHandleOneCharacterText() {
        String plaintext = "X";

        String encrypted = encryptionService.encrypt(plaintext);

        assertThat(encryptionService.decrypt(encrypted)).isEqualTo(plaintext);
    }

    @Test
    void shouldHandleWhitespaceInsideText() {
        String plaintext = "Quick Bite \n Order\t123";

        String encrypted = encryptionService.encrypt(plaintext);

        assertThat(encryptionService.decrypt(encrypted)).isEqualTo(plaintext);
    }

    @Test
    void shouldHandleUtf8Bytes() {
        String plaintext = "你好";

        String encrypted = encryptionService.encrypt(plaintext);
        byte[] plaintextBytes = plaintext.getBytes(StandardCharsets.UTF_8);

        assertThat(encryptionService.decrypt(encrypted).getBytes(StandardCharsets.UTF_8))
                .containsExactly(plaintextBytes);
    }
}