package com.example.eai.service;

import com.example.eai.mapper.OrderMapper;
import com.example.eai.model.CustomerInfo;
import com.example.eai.model.ItemInfo;
import com.example.eai.model.OrderMappingResult;
import com.example.eai.parser.OrderXmlParser;
import com.example.eai.parser.XmlNormalizer;
import com.example.eai.model.Order;
import com.example.eai.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;
import org.xml.sax.SAXException;

import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.util.List;
import java.sql.SQLException;

public class OrderService {

    private static final Logger log =
            LoggerFactory.getLogger(OrderService.class);

    private final XmlNormalizer normalizer =
            new XmlNormalizer();

    private final OrderXmlParser parser =
            new OrderXmlParser();

    private final OrderMapper mapper =
            new OrderMapper();

    public List<Order> saveOrders(
            OrderMappingResult result,
            OrderRepository repository
    ) throws SQLException {

        if (result == null || repository == null) {
            throw new IllegalArgumentException(
                    "Mapping result and repository are required."
            );
        }

        return repository.saveAll(
                result.orders()
        );
    }

    public OrderMappingResult process(String xmlFragment)
            throws ParserConfigurationException,
            IOException,
            SAXException {

        String normalizedXml =
                normalizer.normalize(xmlFragment);

        return processNormalizedXml(normalizedXml);
    }

    public OrderMappingResult processNormalizedXml(
            String normalizedXml
    ) throws ParserConfigurationException,
            IOException,
            SAXException {

        // 1. XML 문서 파싱
        Document document =
                parser.parse(normalizedXml);

        // 2. 고객 및 상품 데이터 추출
        List<CustomerInfo> customers =
                parser.parseCustomers(document);

        List<ItemInfo> items =
                parser.parseItems(document);

        log.info("Parsed customer count: {}",
                customers.size());

        log.info("Parsed item count: {}",
                items.size());

        // 3. 주문 데이터 매핑
        OrderMappingResult result =
                mapper.map(customers, items);

        // 4. 처리 건수 검증
        if (result.totalCount() != items.size()) {

            throw new IllegalStateException(
                    "Order mapping count mismatch."
            );
        }

        // 5. 매핑 결과 기록
        log.info(
                "Order mapping result. Total: {}, Success: {}, Failure: {}",
                result.totalCount(),
                result.successCount(),
                result.failureCount()
        );

        result.errors().forEach(error ->
                log.warn(
                        "Order mapping rejected. ItemNumber: {}, ErrorCode: {}",
                        error.itemNumber(),
                        error.errorCode()
                )
        );

        return result;
    }
}