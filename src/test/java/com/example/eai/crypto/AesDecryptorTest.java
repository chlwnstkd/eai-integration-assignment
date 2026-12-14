package com.example.eai.crypto;

import org.junit.jupiter.api.Test;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class AesDecryptorTest {

    private static final String TEST_PHONE =
            "010-0000-0000";

    @Test
    void decryptValidCiphertext() throws Exception {

        String original = "TEST_DATABASE_PASSWORD";

        String encrypted = encryptForTest(original);

        AesDecryptor decryptor =
                new AesDecryptor(TEST_PHONE);

        String decrypted = decryptor.decrypt(encrypted);

        assertEquals(original, decrypted);
    }

    @Test
    void decryptKoreanText() throws Exception {

        String original = "테스트 주문 정보";

        String encrypted = encryptForTest(original);

        AesDecryptor decryptor =
                new AesDecryptor(TEST_PHONE);

        assertEquals(
                original,
                decryptor.decrypt(encrypted)
        );
    }

    @Test
    void rejectInvalidBase64() throws Exception {

        AesDecryptor decryptor =
                new AesDecryptor(TEST_PHONE);

        assertThrows(
                IllegalArgumentException.class,
                () -> decryptor.decrypt("%%%INVALID%%%")
        );
    }

    @Test
    void rejectEmptyCiphertext() throws Exception {

        AesDecryptor decryptor =
                new AesDecryptor(TEST_PHONE);

        assertThrows(
                IllegalArgumentException.class,
                () -> decryptor.decrypt("")
        );
    }

    @Test
    void rejectInvalidPhoneNumber() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new AesDecryptor("01000000000")
        );
    }

    @Test
    void rejectInvalidCiphertextLength() throws Exception {

        AesDecryptor decryptor =
                new AesDecryptor(TEST_PHONE);

        String invalidCiphertext =
                Base64.getEncoder()
                        .encodeToString(new byte[15]);

        assertThrows(
                GeneralSecurityException.class,
                () -> decryptor.decrypt(invalidCiphertext)
        );
    }

    private String encryptForTest(String original)
            throws Exception {

        MessageDigest digest =
                MessageDigest.getInstance("SHA-1");

        byte[] hash = digest.digest(
                TEST_PHONE.getBytes(
                        StandardCharsets.UTF_8
                )
        );

        byte[] key = Arrays.copyOf(hash, 16);

        SecretKeySpec secretKey =
                new SecretKeySpec(key, "AES");

        Cipher cipher =
                Cipher.getInstance(
                        "AES/ECB/PKCS5Padding"
                );

        cipher.init(
                Cipher.ENCRYPT_MODE,
                secretKey
        );

        byte[] encrypted =
                cipher.doFinal(
                        original.getBytes(
                                StandardCharsets.UTF_8
                        )
                );

        return Base64.getEncoder()
                .encodeToString(encrypted);
    }
}
