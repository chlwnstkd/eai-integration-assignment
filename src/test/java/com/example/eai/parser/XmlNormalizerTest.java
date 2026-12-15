package com.example.eai.parser;

import org.junit.jupiter.api.Test;
import org.xml.sax.SAXException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class XmlNormalizerTest {

    private final XmlNormalizer normalizer =
            new XmlNormalizer();

    private final XmlStructureInspector inspector =
            new XmlStructureInspector();

    @Test
    void normalizeXmlFragment() {

        String fragment = """
                <HEADER>
                    <USER_ID>U001</USER_ID>
                </HEADER>
                <ITEM>
                    <ITEM_ID>I001</ITEM_ID>
                </ITEM>
                """;

        String normalized =
                normalizer.normalize(fragment);

        assertTrue(
                normalized.startsWith("<ROOT>")
        );

        assertTrue(
                normalized.endsWith("</ROOT>")
        );

        assertTrue(
                normalized.contains(fragment)
        );
    }

    @Test
    void parseNormalizedXml() throws Exception {

        String fragment = """
                <HEADER>
                    <USER_ID>U001</USER_ID>
                    <NAME>홍길동</NAME>
                    <ADDRESS>테스트 주소</ADDRESS>
                </HEADER>
                <ITEM>
                    <USER_ID>U001</USER_ID>
                    <ITEM_ID>I001</ITEM_ID>
                    <ITEM_NAME>노트북</ITEM_NAME>
                    <PRICE>1000</PRICE>
                </ITEM>
                <ITEM>
                    <USER_ID>U001</USER_ID>
                    <ITEM_ID>I002</ITEM_ID>
                    <ITEM_NAME>마우스</ITEM_NAME>
                    <PRICE>2000</PRICE>
                </ITEM>
                """;

        String normalized =
                normalizer.normalize(fragment);

        Map<String, Integer> structure =
                inspector.inspect(normalized);

        assertEquals(
                1,
                structure.get("/ROOT").intValue()
        );

        assertEquals(
                1,
                structure.get("/ROOT/HEADER").intValue()
        );

        assertEquals(
                2,
                structure.get("/ROOT/ITEM").intValue()
        );

        assertEquals(
                2,
                structure.get("/ROOT/ITEM/ITEM_ID").intValue()
        );
    }

    @Test
    void rejectEmptyFragment() {

        assertThrows(
                IllegalArgumentException.class,
                () -> normalizer.normalize("")
        );
    }

    @Test
    void rejectNullFragment() {

        assertThrows(
                IllegalArgumentException.class,
                () -> normalizer.normalize(null)
        );
    }

    @Test
    void rejectMalformedXmlAfterNormalization() {

        String fragment =
                "<HEADER><USER_ID>U001</HEADER>";

        String normalized =
                normalizer.normalize(fragment);

        assertThrows(
                SAXException.class,
                () -> inspector.inspect(normalized)
        );
    }
}