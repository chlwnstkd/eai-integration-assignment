package com.example.eai;

import com.example.eai.bootstrap.ApplicationContext;
import com.example.eai.bootstrap.ApplicationInitializer;
import com.example.eai.database.DatabaseConnectionChecker;
import com.example.eai.mapper.OrderMapper;
import com.example.eai.model.ConnectionInfo;
import com.example.eai.model.CustomerInfo;
import com.example.eai.model.ItemInfo;
import com.example.eai.model.OrderData;
import com.example.eai.model.OrderMappingError;
import com.example.eai.model.OrderMappingResult;
import com.example.eai.parser.OrderXmlParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.security.GeneralSecurityException;
import java.sql.SQLException;
import java.util.List;

public class Main {

    private static final Logger log =
            LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {

        log.info("EAI application started.");

        try {

            // 1. 애플리케이션 초기화
            ApplicationInitializer initializer =
                    new ApplicationInitializer();

            ApplicationContext context =
                    initializer.initialize();

            ConnectionInfo connectionInfo =
                    context.connectionInfo();

            log.info("EAI application initialization successful.");

            // 2. DB 연결 및 조회 검사
            DatabaseConnectionChecker databaseChecker =
                    new DatabaseConnectionChecker();

            long orderCount = databaseChecker.check(
                    connectionInfo.orderDatabase(),
                    connectionInfo.applicantKey()
            );

            long shipmentCount = databaseChecker.check(
                    connectionInfo.shipmentDatabase(),
                    connectionInfo.applicantKey()
            );

            log.info("Current order count: {}", orderCount);

            log.info("Current shipment count: {}", shipmentCount);

            // 3. XML 문서 파싱
            OrderXmlParser orderXmlParser =
                    new OrderXmlParser();

            Document document =
                    orderXmlParser.parse(
                            context.sampleXml()
                    );

            // 4. 고객 및 상품 데이터 추출
            List<CustomerInfo> customers =
                    orderXmlParser.parseCustomers(document);

            List<ItemInfo> items =
                    orderXmlParser.parseItems(document);

            log.info("Parsed customer count: {}",
                    customers.size());

            log.info("Parsed item count: {}",
                    items.size());

            // 5. 주문 데이터 매핑
            OrderMapper orderMapper =
                    new OrderMapper();

            OrderMappingResult mappingResult =
                    orderMapper.map(customers, items);

            List<OrderData> orders =
                    mappingResult.orders();

            List<OrderMappingError> errors =
                    mappingResult.errors();

// 6. 매핑 결과 출력
            log.info("Total item count: {}",
                    mappingResult.totalCount());

            log.info("Mapped order count: {}",
                    mappingResult.successCount());

            log.info("Mapping failure count: {}",
                    mappingResult.failureCount());

// 7. 오류 상세 정보 출력
            for (OrderMappingError error : errors) {

                log.warn(
                        "Order mapping rejected. ItemNumber: {}, ErrorCode: {}",
                        error.itemNumber(),
                        error.errorCode()
                );
            }

// 8. 전체 처리 건수 검증
            if (mappingResult.totalCount() != items.size()) {

                throw new IllegalStateException(
                        "Order mapping count mismatch."
                );
            }

            if (orders.isEmpty()) {

                log.warn("No valid orders available.");
            }

            if (mappingResult.hasErrors()) {

                log.warn("Order data mapping completed with errors.");

            } else {

                log.info("Order data mapping completed successfully.");
            }

            // TODO: REST API server
            // TODO: Order ID generation
            // TODO: Order database insert
            // TODO: Receipt FTP upload
            // TODO: Shipment scheduler

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            log.error("Application execution interrupted.");

            System.exit(1);

        } catch (GeneralSecurityException e) {

            log.error("Connection info decryption failed.");

            System.exit(1);

        } catch (CharacterCodingException e) {

            log.error("Sample data character decoding failed.");

            System.exit(1);

        } catch (ParserConfigurationException e) {

            log.error("XML parser configuration failed.");

            System.exit(1);

        } catch (SAXParseException e) {

            log.error(
                    "XML parsing failed. Line: {}, Column: {}",
                    e.getLineNumber(),
                    e.getColumnNumber()
            );

            System.exit(1);

        } catch (SAXException e) {

            log.error("XML processing failed.");

            System.exit(1);

        } catch (SQLException e) {

            log.error(
                    "Database operation failed. SQLState: {}, ErrorCode: {}",
                    e.getSQLState(),
                    e.getErrorCode()
            );

            System.exit(1);

        } catch (IOException e) {

            log.error(
                    "I/O operation failed. Type: {}",
                    e.getClass().getSimpleName()
            );

            System.exit(1);

        } catch (IllegalArgumentException |
                 IllegalStateException e) {

            log.error("Data validation failed: {}",
                    e.getMessage());

            System.exit(1);
        }
    }
}