package com.example.eai;

import com.example.eai.api.OrderApiServer;
import com.example.eai.bootstrap.ApplicationContext;
import com.example.eai.bootstrap.ApplicationInitializer;
import com.example.eai.database.DatabaseConnectionChecker;
import com.example.eai.model.ConnectionInfo;
import com.example.eai.model.OrderMappingResult;
import com.example.eai.service.OrderService;
import com.example.eai.database.OracleConnectionFactory;
import com.example.eai.repository.OrderRepository;
import com.example.eai.config.AppConfig;
import com.example.eai.receipt.ReceiptFileGenerator;
import com.example.eai.service.ReceiptService;
import com.example.eai.ftp.FtpClientFactory;
import com.example.eai.ftp.FtpConnectionChecker;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.nio.file.Path;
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

            // 2. DB 연결 확인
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

            log.info("Current order count: {}",
                    orderCount);

            log.info("Current shipment count: {}",
                    shipmentCount);

            // 3. 주문 Service 생성
            OrderService orderService =
                    new OrderService();

            // 4. 제공 샘플 데이터 매핑 확인
            OrderMappingResult sampleResult =
                    orderService.processNormalizedXml(
                            context.sampleXml()
                    );

            log.info(
                    "Sample mapping completed. Success: {}, Failure: {}",
                    sampleResult.successCount(),
                    sampleResult.failureCount()
            );

            // 주문 DB 연결 Factory 생성
            OracleConnectionFactory orderConnectionFactory =
                    new OracleConnectionFactory(
                            connectionInfo.orderDatabase()
                    );

            // 주문 Repository 생성
            OrderRepository orderRepository =
                    new OrderRepository(
                            orderConnectionFactory,
                            connectionInfo.applicantKey()
                    );

            // 영수증 파일 생성 객체
            ReceiptFileGenerator receiptFileGenerator =
                    new ReceiptFileGenerator(
                            Path.of("receipts"),
                            AppConfig.getApplicantName()
                    );

            // 영수증 업무 처리 서비스
            ReceiptService receiptService =
                    new ReceiptService(
                            orderRepository,
                            receiptFileGenerator
                    );

            // 기존 주문의 영수증 파일 생성
            receiptService.generatePendingReceipts();

            // FTP 연결 Factory 생성
            FtpClientFactory ftpClientFactory =
                    new FtpClientFactory(
                            connectionInfo.ftp()
                    );

            // FTP 연결 검사 객체 생성
            FtpConnectionChecker ftpChecker =
                    new FtpConnectionChecker(
                            ftpClientFactory
                    );

            // FTP 서버 접속 및 목록 조회
            ftpChecker.check();

            // REST API 서버 생성
            OrderApiServer apiServer =
                    new OrderApiServer(
                            8080,
                            orderService,
                            orderRepository
                    );

            // 6. 프로그램 종료 시 서버 정리
            Runtime.getRuntime().addShutdownHook(
                    new Thread(
                            apiServer::close,
                            "eai-shutdown"
                    )
            );

            // 7. REST API 서버 실행
            apiServer.start();

            log.info("EAI application is ready.");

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

            log.error("Sample character decoding failed.");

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