package com.example.eai.parser;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.io.StringReader;
import java.util.LinkedHashMap;
import java.util.Map;

public class XmlStructureInspector {

    public Map<String, Integer> inspect(String xml)
            throws ParserConfigurationException,
            IOException,
            SAXException {

        if (xml == null || xml.isBlank()) {
            throw new IllegalArgumentException(
                    "XML data is empty."
            );
        }

        // 1. XML 파서 팩토리 생성
        DocumentBuilderFactory factory =
                DocumentBuilderFactory.newInstance();

        // 2. 안전한 XML 파싱 설정
        factory.setFeature(
                XMLConstants.FEATURE_SECURE_PROCESSING,
                true
        );

        factory.setFeature(
                "http://apache.org/xml/features/disallow-doctype-decl",
                true
        );

        factory.setAttribute(
                XMLConstants.ACCESS_EXTERNAL_DTD,
                ""
        );

        factory.setAttribute(
                XMLConstants.ACCESS_EXTERNAL_SCHEMA,
                ""
        );

        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        factory.setNamespaceAware(true);

        // 3. XML 파서 생성
        DocumentBuilder builder =
                factory.newDocumentBuilder();

        // 파싱 오류가 발생해도 XML 원문을 출력하지 않음
        builder.setErrorHandler(new DefaultHandler() {

            @Override
            public void error(SAXParseException e)
                    throws SAXException {
                throw e;
            }

            @Override
            public void fatalError(SAXParseException e)
                    throws SAXException {
                throw e;
            }
        });

        // 4. XML 문자열을 Document로 변환
        Document document = builder.parse(
                new InputSource(new StringReader(xml))
        );

        // 5. 최상위 태그 조회
        Element root = document.getDocumentElement();

        // 6. 태그 경로와 등장 횟수 저장
        Map<String, Integer> structure =
                new LinkedHashMap<>();

        // 7. XML 트리 순회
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

        // 동일한 경로가 존재하면 횟수 증가
        structure.merge(
                currentPath,
                1,
                Integer::sum
        );

        NodeList children = element.getChildNodes();

        for (int i = 0; i < children.getLength(); i++) {

            Node child = children.item(i);

            // XML 요소 태그만 탐색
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