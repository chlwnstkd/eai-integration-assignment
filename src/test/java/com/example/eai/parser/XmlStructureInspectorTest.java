package com.example.eai.parser;

import org.junit.jupiter.api.Test;
import org.xml.sax.SAXException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class XmlStructureInspectorTest {

    private final XmlStructureInspector inspector =
            new XmlStructureInspector();

    @Test
    void inspectValidXml() throws Exception {

        String xml = """
                <Orders>
                    <Order>
                        <ORDER_ID>O001</ORDER_ID>
                        <NAME>홍길동</NAME>
                    </Order>
                    <Order>
                        <ORDER_ID>O002</ORDER_ID>
                        <NAME>김철수</NAME>
                    </Order>
                </Orders>
                """;

        Map<String, Integer> structure =
                inspector.inspect(xml);

        assertEquals(
                1,
                structure.get("/Orders").intValue()
        );

        assertEquals(
                2,
                structure.get("/Orders/Order").intValue()
        );

        assertEquals(
                2,
                structure.get(
                        "/Orders/Order/ORDER_ID"
                ).intValue()
        );

        assertEquals(
                2,
                structure.get(
                        "/Orders/Order/NAME"
                ).intValue()
        );
    }

    @Test
    void ignoreTextAndComments() throws Exception {

        String xml = """
                <Order>
                    <!-- Test comment -->
                    <NAME>홍길동</NAME>
                </Order>
                """;

        Map<String, Integer> structure =
                inspector.inspect(xml);

        assertEquals(2, structure.size());

        assertTrue(
                structure.containsKey("/Order")
        );

        assertTrue(
                structure.containsKey("/Order/NAME")
        );
    }

    @Test
    void rejectMalformedXml() {

        String xml = "<Order><NAME>test</Order>";

        assertThrows(
                SAXException.class,
                () -> inspector.inspect(xml)
        );
    }

    @Test
    void rejectEmptyXml() {

        assertThrows(
                IllegalArgumentException.class,
                () -> inspector.inspect("")
        );
    }

    @Test
    void rejectDoctypeDeclaration() {

        String xml = """
                <!DOCTYPE Order [
                    <!ELEMENT Order ANY>
                ]>
                <Order/>
                """;

        assertThrows(
                SAXException.class,
                () -> inspector.inspect(xml)
        );
    }
}