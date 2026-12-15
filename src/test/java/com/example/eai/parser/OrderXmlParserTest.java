package com.example.eai.parser;

import com.example.eai.model.CustomerInfo;
import com.example.eai.model.ItemInfo;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OrderXmlParserTest {

    private final OrderXmlParser parser =
            new OrderXmlParser();

    private static final String TEST_XML = """
            <ROOT>
                <HEADER>
                    <USER_ID>U001</USER_ID>
                    <NAME>홍길동</NAME>
                    <ADDRESS>테스트 주소</ADDRESS>
                </HEADER>
                <ITEM>
                    <USER_ID>U001</USER_ID>
                    <ITEM_ID>I001</ITEM_ID>
                    <ITEM_NAME>노트북</ITEM_NAME>
                    <PRICE>10000</PRICE>
                </ITEM>
            </ROOT>
            """;

    @Test
    void parseCustomers() throws Exception {

        Document document = parser.parse(TEST_XML);

        List<CustomerInfo> customers =
                parser.parseCustomers(document);

        assertEquals(1, customers.size());

        assertEquals(
                "U001",
                customers.get(0).userId()
        );

        assertEquals(
                "홍길동",
                customers.get(0).name()
        );

        assertEquals(
                "테스트 주소",
                customers.get(0).address()
        );
    }

    @Test
    void parseItems() throws Exception {

        Document document = parser.parse(TEST_XML);

        List<ItemInfo> items =
                parser.parseItems(document);

        assertEquals(1, items.size());

        assertEquals(
                "I001",
                items.get(0).itemId()
        );

        assertEquals(
                "노트북",
                items.get(0).itemName()
        );

        assertEquals(
                "10000",
                items.get(0).price()
        );
    }

    @Test
    void rejectMissingName() throws Exception {

        String xml = TEST_XML.replace(
                "<NAME>홍길동</NAME>",
                ""
        );

        Document document = parser.parse(xml);

        assertThrows(
                IllegalArgumentException.class,
                () -> parser.parseCustomers(document)
        );
    }

    @Test
    void rejectDuplicateUserIdField() throws Exception {

        String xml = TEST_XML.replace(
                "<NAME>홍길동</NAME>",
                "<USER_ID>U002</USER_ID><NAME>홍길동</NAME>"
        );

        Document document = parser.parse(xml);

        assertThrows(
                IllegalArgumentException.class,
                () -> parser.parseCustomers(document)
        );
    }

    @Test
    void rejectInvalidPrice() throws Exception {

        String xml = TEST_XML.replace(
                "<PRICE>10000</PRICE>",
                "<PRICE>ABC</PRICE>"
        );

        Document document = parser.parse(xml);

        assertThrows(
                IllegalArgumentException.class,
                () -> parser.parseItems(document)
        );
    }

    @Test
    void rejectNegativePrice() throws Exception {

        String xml = TEST_XML.replace(
                "<PRICE>10000</PRICE>",
                "<PRICE>-10000</PRICE>"
        );

        Document document = parser.parse(xml);

        assertThrows(
                IllegalArgumentException.class,
                () -> parser.parseItems(document)
        );
    }

    @Test
    void rejectUnexpectedRoot() {

        assertThrows(
                IllegalArgumentException.class,
                () -> parser.parse("<ORDERS/>")
        );
    }
}