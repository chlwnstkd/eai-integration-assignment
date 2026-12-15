package com.example.eai.parser;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

public class XmlStructureInspector {

    private final SecureXmlParser xmlParser =
            new SecureXmlParser();

    public Map<String, Integer> inspect(String xml)
            throws ParserConfigurationException,
            IOException,
            SAXException {

        Document document = xmlParser.parse(xml);

        Element root = document.getDocumentElement();

        Map<String, Integer> structure =
                new LinkedHashMap<>();

        traverse(root, "", structure);

        return structure;
    }

    private void traverse(
            Element element,
            String parentPath,
            Map<String, Integer> structure
    ) {

        String currentPath =
                parentPath + "/" + element.getTagName();

        structure.merge(
                currentPath,
                1,
                Integer::sum
        );

        NodeList children = element.getChildNodes();

        for (int i = 0; i < children.getLength(); i++) {

            Node child = children.item(i);

            if (child.getNodeType() == Node.ELEMENT_NODE) {

                traverse(
                        (Element) child,
                        currentPath,
                        structure
                );
            }
        }
    }
}