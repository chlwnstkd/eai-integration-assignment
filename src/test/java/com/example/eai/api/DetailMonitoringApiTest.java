package com.example.eai.api;

import com.example.eai.database.OracleConnectionFactory;
import com.example.eai.model.DatabaseConnectionInfo;
import com.example.eai.model.OrderStatus;
import com.example.eai.model.Shipment;
import com.example.eai.monitoring.IntegrationErrorHistory;
import com.example.eai.monitoring.IntegrationType;
import com.example.eai.monitoring.OrderDetailService;
import com.example.eai.repository.OrderRepository;
import com.example.eai.repository.ReceiptHistoryRepository;
import com.example.eai.repository.ShipmentRepository;
import com.example.eai.service.OrderService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DetailMonitoringApiTest {

    @TempDir
    Path tempDirectory;

    private final HttpClient client =
            HttpClient.newHttpClient();

    private final ObjectMapper mapper =
            new ObjectMapper();

    @Test
    void returnOrderDetails()
            throws Exception {

        try (OrderApiServer server = createServer()) {

            server.start();

            var response =
                    send(server, "/api/orders/O001", "GET");

            assertEquals(200, response.statusCode());

            var body =
                    mapper.readTree(response.body());

            assertEquals(
                    "O001",
                    body.path("orderId").asText()
            );

            assertTrue(
                    body.path("receiptReviewRequired")
                            .asBoolean()
            );
        }
    }

    @Test
    void returnMissingOrder()
            throws Exception {

        try (OrderApiServer server = createServer()) {

            server.start();

            var response =
                    send(server, "/api/orders/O999", "GET");

            assertEquals(404, response.statusCode());
        }
    }

    @Test
    void returnRecentErrorsAndHeldTransfers()
            throws Exception {

        try (OrderApiServer server = createServer()) {

            server.start();

            var response =
                    send(
                            server,
                            "/api/monitoring/errors",
                            "GET"
                    );

            assertEquals(200, response.statusCode());

            var body =
                    mapper.readTree(response.body());

            assertEquals(
                    1,
                    body.path("recentErrorCount").asInt()
            );

            assertEquals(
                    1,
                    body.path("heldTransferCount").asInt()
            );

            assertEquals(
                    "O001",
                    body.path("heldTransfers")
                            .get(0)
                            .path("orderId")
                            .asText()
            );
        }
    }

    @Test
    void rejectPostToOrderDetail()
            throws Exception {

        try (OrderApiServer server = createServer()) {

            server.start();

            var response =
                    send(
                            server,
                            "/api/orders/O001",
                            "POST"
                    );

            assertEquals(405, response.statusCode());
        }
    }

    @Test
    void rejectInvalidDetailPath()
            throws Exception {

        try (OrderApiServer server = createServer()) {

            server.start();

            var response =
                    send(
                            server,
                            "/api/orders/invalid",
                            "GET"
                    );

            assertEquals(404, response.statusCode());
        }
    }

    @Test
    void rejectPostToErrorHistory()
            throws Exception {

        try (OrderApiServer server = createServer()) {

            server.start();

            var response =
                    send(
                            server,
                            "/api/monitoring/errors",
                            "POST"
                    );

            assertEquals(405, response.statusCode());
        }
    }

    private OrderApiServer createServer()
            throws Exception {

        ReceiptHistoryRepository history =
                new ReceiptHistoryRepository(
                        tempDirectory,
                        "TEST_KEY"
                );

        history.holdLegacyOrder("O001");

        IntegrationErrorHistory errors =
                new IntegrationErrorHistory();

        errors.record(
                "O001",
                IntegrationType.RECEIPT,
                "FTP_UPLOAD",
                "IO_ERROR"
        );

        OrderRepository orders =
                new OrderRepository(
                        blockedFactory("ORDER_TB"),
                        "TEST_KEY"
                ) {

                    @Override
                    public Optional<OrderStatus>
                    findStatusById(String orderId) {

                        return "O001".equals(orderId)
                                ? Optional.of(
                                OrderStatus.RECEIVED
                        )
                                : Optional.empty();
                    }
                };

        ShipmentRepository shipments =
                new ShipmentRepository(
                        blockedFactory("SHIPMENT_TB"),
                        "TEST_KEY"
                ) {

                    @Override
                    public Optional<Shipment>
                    findByOrderId(String orderId) {

                        return Optional.empty();
                    }
                };

        OrderDetailService detailService =
                new OrderDetailService(
                        orders,
                        shipments,
                        history,
                        errors
                );

        OrderApiServer server =
                new OrderApiServer(
                        0,
                        new OrderService()
                );

        server.registerDetailMonitoring(
                detailService,
                errors,
                history
        );

        return server;
    }

    private OracleConnectionFactory blockedFactory(
            String table
    ) {

        return new OracleConnectionFactory(
                new DatabaseConnectionInfo(
                        "jdbc:oracle:thin:@localhost:1521/XEPDB1",
                        "test",
                        "test",
                        table
                )
        ) {

            @Override
            public Connection getConnection() {

                throw new AssertionError(
                        "Real DB access is not allowed."
                );
            }
        };
    }

    private HttpResponse<String> send(
            OrderApiServer server,
            String path,
            String method
    ) throws Exception {

        HttpRequest request =
                HttpRequest.newBuilder(
                                URI.create(
                                        "http://127.0.0.1:"
                                                + server.getPort()
                                                + path
                                )
                        )
                        .timeout(Duration.ofSeconds(5))
                        .method(
                                method,
                                HttpRequest.BodyPublishers.noBody()
                        )
                        .build();

        return client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }
}