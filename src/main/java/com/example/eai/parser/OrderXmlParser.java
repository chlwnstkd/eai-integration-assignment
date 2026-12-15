package com.example.eai.parser;

import com.example.eai.model.CustomerInfo;
import com.example.eai.model.ItemInfo;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class OrderXmlParser {

    private final SecureXmlParser xmlParser =
            new SecureXmlParser();

    public Document parse(String normalizedXml)
            throws ParserConfigurationException,
            IOException,
            SAXException {

        Document document =
                xmlParser.parse(normalizedXml);

        Element root = document.getDocumentElement();

        if (!"ROOT".equals(root.getTagName())) {
            throw new IllegalArgumentException(
                    "Unexpected XML root element."
            );
        }

        NodeList children = root.getChildNodes();

        for (int i = 0; i < children.getLength(); i++) {

            Node node = children.item(i);

            if (node instanceof Element element) {

                String tag = element.getTagName();

                if (!"HEADER".equals(tag)
                        && !"ITEM".equals(tag)) {

                    throw new IllegalArgumentException(
                            "Unexpected XML element."
                    );
                }

            } else if (
                    node.getNodeType() == Node.TEXT_NODE
                            && !node.getTextContent().isBlank()
            ) {

                throw new IllegalArgumentException(
                        "Unexpected XML text."
                );
            }
        }

        return document;
    }

    public List<CustomerInfo> parseCustomers(
            Document document
    ) {

        List<CustomerInfo> customers =
                new ArrayList<>();

        for (Element header :
                getDirectElements(
                        document.getDocumentElement(),
                        "HEADER"
                )) {

            CustomerInfo customer =
                    new CustomerInfo(
                            getRequiredText(header, "USER_ID"),
                            getRequiredText(header, "NAME"),
                            getRequiredText(header, "ADDRESS")
                    );

            customers.add(customer);
        }

        if (customers.isEmpty()) {
            throw new IllegalArgumentException(
                    "No customer data found."
            );
        }

        return customers;
    }

    public List<ItemInfo> parseItems(
            Document document
    ) {

        List<ItemInfo> items =
                new ArrayList<>();

        for (Element item :
                getDirectElements(
                        document.getDocumentElement(),
                        "ITEM"
                )) {

            String price =
                    getRequiredText(item, "PRICE");

            validatePrice(price);

            ItemInfo itemInfo =
                    new ItemInfo(
                            getRequiredText(item, "USER_ID"),
                            getRequiredText(item, "ITEM_ID"),
                            getRequiredText(item, "ITEM_NAME"),
                            price
                    );

            items.add(itemInfo);
        }

        if (items.isEmpty()) {
            throw new IllegalArgumentException(
                    "No item data found."
            );
        }

        return items;
    }

    private List<Element> getDirectElements(
            Element parent,
            String tagName
    ) {

        List<Element> elements =
                new ArrayList<>();

        NodeList children = parent.getChildNodes();

        for (int i = 0; i < children.getLength(); i++) {

            Node node = children.item(i);

            if (node instanceof Element element
                    && tagName.equals(element.getTagName())) {

                elements.add(element);
            }
        }

        return elements;
    }

    private String getRequiredText(
            Element parent,
            String tagName
    ) {

        List<Element> elements =
                getDirectElements(parent, tagName);

        if (elements.size() != 1) {
            throw new IllegalArgumentException(
                    "Missing or duplicate XML field: "
                            + tagName
            );
        }

        Element element = elements.get(0);

        NodeList children = element.getChildNodes();

        for (int i = 0; i < children.getLength(); i++) {

            if (children.item(i)
                    .getNodeType() == Node.ELEMENT_NODE) {

                throw new IllegalArgumentException(
                        "Nested XML field: " + tagName
                );
            }
        }

        String value =
                element.getTextContent().strip();

        if (value.isBlank()) {
            throw new IllegalArgumentException(
                    "Empty XML field: " + tagName
            );
        }

        return value;
    }

    private void validatePrice(String price) {

        try {

            BigDecimal value = new BigDecimal(price);

            if (value.signum() < 0) {
                throw new IllegalArgumentException(
                        "PRICE must not be negative."
                );
            }

        } catch (NumberFormatException e) {

            throw new IllegalArgumentException(
                    "Invalid PRICE format."
            );
        }
    }
}