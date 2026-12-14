package com.example.eai.crypto;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;

public class AesDecryptor {

    private static final String KEY_ALGORITHM = "AES";
    private static final String HASH_ALGORITHM = "SHA-1";

    private static final String TRANSFORMATION =
            "AES/ECB/PKCS5Padding";

    private static final int KEY_LENGTH = 16;

    private final SecretKeySpec secretKey;

    public AesDecryptor(String phoneNumber)
            throws GeneralSecurityException {

        if (phoneNumber == null
                || !phoneNumber.matches("010-\\d{4}-\\d{4}")) {

            throw new IllegalArgumentException(
                    "Invalid phone number format."
            );
        }

        this.secretKey = createSecretKey(phoneNumber);
    }

    private SecretKeySpec createSecretKey(String phoneNumber)
            throws GeneralSecurityException {

        // 1. 휴대폰 번호를 UTF-8 바이트 배열로 변환
        byte[] phoneBytes =
                phoneNumber.getBytes(StandardCharsets.UTF_8);

        // 2. SHA-1 해시 객체 생성
        MessageDigest messageDigest =
                MessageDigest.getInstance(HASH_ALGORITHM);

        // 3. SHA-1 해싱 (20바이트)
        byte[] hash = messageDigest.digest(phoneBytes);

        // 4. 앞의 16바이트 추출
        byte[] keyBytes =
                Arrays.copyOf(hash, KEY_LENGTH);

        // 5. AES 비밀키 생성
        return new SecretKeySpec(
                keyBytes,
                KEY_ALGORITHM
        );
    }

    public String decrypt(String encryptedText)
            throws GeneralSecurityException {

        if (encryptedText == null
                || encryptedText.isBlank()) {

            throw new IllegalArgumentException(
                    "Encrypted text is empty."
            );
        }

        // 1. Base64 디코딩
        byte[] encryptedBytes =
                Base64.getDecoder().decode(encryptedText);

        // 2. AES Cipher 생성
        Cipher cipher =
                Cipher.getInstance(TRANSFORMATION);

        // 3. 복호화 모드 및 비밀키 설정
        cipher.init(
                Cipher.DECRYPT_MODE,
                secretKey
        );

        // 4. 실제 복호화
        byte[] decryptedBytes =
                cipher.doFinal(encryptedBytes);

        // 5. 평문 문자열 반환
        return new String(
                decryptedBytes,
                StandardCharsets.UTF_8
        );
    }
}
