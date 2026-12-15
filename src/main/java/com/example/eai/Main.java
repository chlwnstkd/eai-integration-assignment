package com.example.eai;

import com.example.eai.bootstrap.ApplicationContext;
import com.example.eai.bootstrap.ApplicationInitializer;
import com.example.eai.database.DatabaseConnectionChecker;
import com.example.eai.model.ConnectionInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.security.GeneralSecurityException;
import java.sql.SQLException;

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

            log.info("Order database configuration ready.");
            log.info("Shipment database configuration ready.");
            log.info("FTP configuration ready.");

            log.info("Normalized sample XML length: {}",
                    context.sampleXml().length());

            log.info("EAI application initialization successful.");

            // 2. DB 연결 검사 객체 생성
            DatabaseConnectionChecker databaseChecker =
                    new DatabaseConnectionChecker();

            // 3. 주문 DB 연결 및 SELECT 검증
            long orderCount = databaseChecker.check(
                    connectionInfo.orderDatabase(),
                    connectionInfo.applicantKey()
            );

            // 4. 배송 DB 연결 및 SELECT 검증
            long shipmentCount = databaseChecker.check(
                    connectionInfo.shipmentDatabase(),
                    connectionInfo.applicantKey()
            );

            // 5. 검증 결과 출력
            log.info("Current order count: {}", orderCount);

            log.info("Current shipment count: {}", shipmentCount);

            log.info("All database connection checks completed.");

            // TODO: Order XML parsing
            // TODO: REST API server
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

            log.error("Invalid application data or configuration.");

            System.exit(1);
        }
    }
}