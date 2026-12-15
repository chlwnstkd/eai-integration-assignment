package com.example.eai.decoder;

import org.junit.jupiter.api.Test;

import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class SampleDataDecoderTest {

    private final SampleDataDecoder decoder =
            new SampleDataDecoder();

    @Test
    void decodeValidXml() throws Exception {

        String originalXml =
                "<Order><PRICE>1000</PRICE></Order>";

        String encoded = encodeForTest(originalXml);

        String decoded = decoder.decode(encoded);

        assertEquals(originalXml, decoded);
    }

    @Test
    void decodeKoreanXml() throws Exception {

        String originalXml =
                "<Order><NAME>홍길동</NAME></Order>";

        String encoded = encodeForTest(originalXml);

        assertEquals(
                originalXml,
                decoder.decode(encoded)
        );
    }

    @Test
    void rejectEmptyData() {

        assertThrows(
                IllegalArgumentException.class,
                () -> decoder.decode("")
        );
    }

    @Test
    void rejectInvalidBase64() {

        assertThrows(
                IllegalArgumentException.class,
                () -> decoder.decode("%%%INVALID%%%")
        );
    }

    @Test
    void rejectMalformedEucKr() {

        byte[] invalidBytes = {
                (byte) 0xA1
        };

        String encoded = Base64.getEncoder()
                .encodeToString(invalidBytes);

        assertThrows(
                CharacterCodingException.class,
                () -> decoder.decode(encoded)
        );
    }

    private String encodeForTest(String xml) {

        byte[] bytes = xml.getBytes(
                Charset.forName("EUC-KR")
        );

        return Base64.getEncoder()
                .encodeToString(bytes);
    }
}