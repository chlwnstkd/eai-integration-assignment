package com.example.eai;

import com.example.eai.api.OrderApiServer;
import com.example.eai.bootstrap.ApplicationContext;
import com.example.eai.bootstrap.ApplicationInitializer;
import com.example.eai.config.AppConfig;
import com.example.eai.config.SchedulerConfig;
import com.example.eai.database.DatabaseConnectionChecker;
import com.example.eai.database.OracleConnectionFactory;
import com.example.eai.ftp.FtpClientFactory;
import com.example.eai.ftp.FtpConnectionChecker;
import com.example.eai.ftp.FtpFileUploader;
import com.example.eai.model.ConnectionInfo;
import com.example.eai.model.OrderMappingResult;
import com.example.eai.monitoring.IntegrationErrorHistory;
import com.example.eai.monitoring.IntegrationMetrics;
import com.example.eai.monitoring.MonitorService;
import com.example.eai.monitoring.OrderDetailService;
import com.example.eai.receipt.ReceiptFileGenerator;
import com.example.eai.repository.OrderRepository;
import com.example.eai.repository.ReceiptHistoryRepository;
import com.example.eai.repository.ShipmentRepository;
import com.example.eai.scheduler.ReceiptScheduler;
import com.example.eai.scheduler.ShipmentScheduler;
import com.example.eai.service.OrderService;
import com.example.eai.service.ReceiptService;
import com.example.eai.service.ShipmentService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.sql.SQLException;

public class Main {

    private static final Logger log =
            LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {

        log.info("EAI application started.");

        try {

            // 1. 실행 환경 설정
            SchedulerConfig schedulerConfig =
                    SchedulerConfig.load();

            IntegrationMetrics metrics =
                    new IntegrationMetrics();

            IntegrationErrorHistory errorHistory =
                    new IntegrationErrorHistory(200);

            log.info(
                    "Runtime configuration loaded. {}",
                    schedulerConfig
            );

            // 2. 애플리케이션 초기화
            ApplicationInitializer initializer =
                    new ApplicationInitializer();

            ApplicationContext context =
                    initializer.initialize();

            ConnectionInfo connectionInfo =
                    context.connectionInfo();

            // 3. DB 연결 확인
            checkDatabaseConnections(connectionInfo);

            // 4. 주문 Service 생성
            OrderService orderService =
                    new OrderService();

            // 5. 샘플 데이터 매핑 검증
            OrderMappingResult sampleResult =
                    orderService.processNormalizedXml(
                            context.sampleXml()
                    );

            log.info(
                    "Sample mapping completed. Success: {}, Failure: {}",
                    sampleResult.successCount(),
                    sampleResult.failureCount()
            );

            // 6. DB Connection Factory 생성
            OracleConnectionFactory orderConnectionFactory =
                    new OracleConnectionFactory(
                            connectionInfo.orderDatabase()
                    );

            OracleConnectionFactory shipmentConnectionFactory =
                    new OracleConnectionFactory(
                            connectionInfo.shipmentDatabase()
                    );

            // 7. Repository 생성
            OrderRepository orderRepository =
                    new OrderRepository(
                            orderConnectionFactory,
                            connectionInfo.applicantKey()
                    );

            ShipmentRepository shipmentRepository =
                    new ShipmentRepository(
                            shipmentConnectionFactory,
                            connectionInfo.applicantKey()
                    );

            ReceiptHistoryRepository receiptHistoryRepository =
                    new ReceiptHistoryRepository(
                            Path.of("data", "receipt-history"),
                            connectionInfo.applicantKey()
                    );

            // 8. 영수증 파일 생성 객체
            ReceiptFileGenerator receiptFileGenerator =
                    new ReceiptFileGenerator(
                            Path.of("receipts"),
                            AppConfig.getApplicantName()
                    );

            // 9. FTP 연결 및 업로드 객체
            FtpClientFactory ftpClientFactory =
                    new FtpClientFactory(
                            connectionInfo.ftp()
                    );

            FtpFileUploader ftpFileUploader =
                    new FtpFileUploader(
                            ftpClientFactory
                    );

            // 10. FTP 연결 상태 확인
            boolean ftpAvailable =
                    checkFtpConnection(ftpClientFactory);

            // 11. 업무 Service 생성
            ReceiptService receiptService =
                    new ReceiptService(
                            orderRepository,
                            receiptFileGenerator,
                            ftpFileUploader,
                            receiptHistoryRepository,
                            errorHistory
                    );

            ShipmentService shipmentService =
                    new ShipmentService(
                            orderRepository,
                            shipmentRepository,
                            errorHistory
                    );

            // 12. 개별 주문 조회 Service 생성
            OrderDetailService orderDetailService =
                    new OrderDetailService(
                            orderRepository,
                            shipmentRepository,
                            receiptHistoryRepository,
                            errorHistory
                    );

            // 13. Scheduler 생성
            ReceiptScheduler receiptScheduler =
                    new ReceiptScheduler(
                            receiptService,
                            5,
                            schedulerConfig.receiptDelaySeconds(),
                            schedulerConfig.receiptBatchSize(),
                            metrics
                    );

            ShipmentScheduler shipmentScheduler =
                    new ShipmentScheduler(
                            shipmentService,
                            5,
                            schedulerConfig.shipmentDelaySeconds(),
                            schedulerConfig.shipmentBatchSize(),
                            metrics
                    );

            // 14. 전체 모니터링 Service 생성
            MonitorService monitorService =
                    new MonitorService(
                            orderRepository,
                            connectionInfo,
                            metrics,
                            receiptScheduler::isRunning,
                            shipmentScheduler::isRunning
                    );

            OrderApiServer apiServer = null;

            try {

                // 15. REST API 서버 생성
                apiServer = new OrderApiServer(
                        schedulerConfig.apiPort(),
                        orderService,
                        orderRepository,
                        metrics,
                        monitorService::getMonitoringStatus
                );

                // 16. 개별 주문 및 오류 모니터링 API 등록
                apiServer.registerDetailMonitoring(
                        orderDetailService,
                        errorHistory,
                        receiptHistoryRepository
                );

                log.info(
                        "Order detail and error monitoring APIs registered."
                );

                OrderApiServer runningApiServer =
                        apiServer;

                // 17. 종료 처리 등록
                Runtime.getRuntime().addShutdownHook(
                        new Thread(
                                () -> shutdown(
                                        runningApiServer,
                                        receiptScheduler,
                                        shipmentScheduler
                                ),
                                "eai-shutdown"
                        )
                );

                // 18. REST API 서버 실행
                apiServer.start();

                // 19. 영수증 Scheduler 실행 여부
                if (schedulerConfig.canStartReceiptScheduler()
                        && ftpAvailable) {

                    receiptScheduler.start();

                } else {

                    log.warn(
                            "Receipt scheduler disabled. Enabled: {}, PolicyConfirmed: {}, FtpAvailable: {}",
                            schedulerConfig.receiptEnabled(),
                            schedulerConfig.ftpNoOverwriteConfirmed(),
                            ftpAvailable
                    );
                }

                // 20. 배송 Scheduler 실행 여부
                if (schedulerConfig.shipmentEnabled()) {

                    shipmentScheduler.start();

                } else {

                    log.info(
                            "Shipment scheduler disabled."
                    );
                }

                // 21. 최종 실행 상태
                log.info(
                        "Application runtime status. ReceiptScheduler: {}, ShipmentScheduler: {}",
                        receiptScheduler.isRunning(),
                        shipmentScheduler.isRunning()
                );

                log.info("EAI application is ready.");

            } catch (IOException | RuntimeException e) {

                // 시작 도중 오류가 발생하면
                // 이미 생성된 실행 자원을 정리
                shutdown(
                        apiServer,
                        receiptScheduler,
                        shipmentScheduler
                );

                throw e;
            }

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            log.error(
                    "Application execution interrupted."
            );

            System.exit(1);

        } catch (GeneralSecurityException e) {

            log.error(
                    "Connection info decryption failed."
            );

            System.exit(1);

        } catch (CharacterCodingException e) {

            log.error(
                    "Sample character decoding failed."
            );

            System.exit(1);

        } catch (ParserConfigurationException e) {

            log.error(
                    "XML parser configuration failed."
            );

            System.exit(1);

        } catch (SAXParseException e) {

            log.error(
                    "XML parsing failed. Line: {}, Column: {}",
                    e.getLineNumber(),
                    e.getColumnNumber()
            );

            System.exit(1);

        } catch (SAXException e) {

            log.error(
                    "XML processing failed."
            );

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

            log.error(
                    "Invalid application data or configuration."
            );

            System.exit(1);
        }
    }

    // Oracle DB 연결 및 현재 저장 건수 확인
    private static void checkDatabaseConnections(
            ConnectionInfo connectionInfo
    ) throws SQLException {

        DatabaseConnectionChecker checker =
                new DatabaseConnectionChecker();

        long orderCount = checker.check(
                connectionInfo.orderDatabase(),
                connectionInfo.applicantKey()
        );

        long shipmentCount = checker.check(
                connectionInfo.shipmentDatabase(),
                connectionInfo.applicantKey()
        );

        log.info(
                "Current order count: {}",
                orderCount
        );

        log.info(
                "Current shipment count: {}",
                shipmentCount
        );
    }

    // FTP 서버 연결 상태 확인
    private static boolean checkFtpConnection(
            FtpClientFactory clientFactory
    ) {

        try {

            FtpConnectionChecker checker =
                    new FtpConnectionChecker(
                            clientFactory
                    );

            checker.check();

            return true;

        } catch (IOException | RuntimeException e) {

            log.warn(
                    "FTP unavailable at startup. Type: {}",
                    e.getClass().getSimpleName()
            );

            return false;
        }
    }

    // 애플리케이션 종료 처리
    private static synchronized void shutdown(
            OrderApiServer apiServer,
            ReceiptScheduler receiptScheduler,
            ShipmentScheduler shipmentScheduler
    ) {

        log.info(
                "EAI application shutdown requested."
        );

        closeSafely(
                apiServer,
                "REST API"
        );

        closeSafely(
                receiptScheduler,
                "Receipt scheduler"
        );

        closeSafely(
                shipmentScheduler,
                "Shipment scheduler"
        );

        log.info(
                "EAI application shutdown steps completed."
        );
    }

    // 개별 자원 안전 종료
    private static void closeSafely(
            AutoCloseable resource,
            String resourceName
    ) {

        if (resource == null) {

            return;
        }

        try {

            resource.close();

            log.info(
                    "Resource close returned. Name: {}",
                    resourceName
            );

        } catch (Exception e) {

            log.error(
                    "Resource close failed. Name: {}, Type: {}",
                    resourceName,
                    e.getClass().getSimpleName()
            );
        }
    }
}