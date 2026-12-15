package com.example.eai.decoder;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.util.Base64;

public class SampleDataDecoder {

    private static final Charset EUC_KR =
            Charset.forName("EUC-KR");

    public String decode(String encodedData)
            throws CharacterCodingException {

        if (encodedData == null
                || encodedData.isBlank()) {

            throw new IllegalArgumentException(
                    "Sample data is empty."
            );
        }

        // 1. Base64 문자열을 바이트 배열로 변환
        byte[] decodedBytes =
                Base64.getDecoder().decode(encodedData);

        // 2. EUC-KR 바이트를 Java 문자열로 변환
        return EUC_KR.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(decodedBytes))
                .toString();
    }
}