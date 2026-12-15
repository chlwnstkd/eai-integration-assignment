package com.example.eai.api;

import com.example.eai.monitoring.DatabaseStatus;
import com.example.eai.monitoring.IntegrationMetrics;
import com.example.eai.monitoring.IntegrationType;
import com.example.eai.monitoring.MonitoringResponse;
import com.example.eai.service.OrderService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MonitoringApiTest {

    private final HttpClient client =
            HttpClient.newBuilder()
                    .connectTimeout(
                            Duration.ofSeconds(5)
                    )
                    .build();

    private final ObjectMapper objectMapper =
            new ObjectMapper();

    private final IntegrationMetrics metrics =
            new IntegrationMetrics();

    @Test
    void returnHealthStatus()
            throws Exception {

        try (OrderApiServer server =
                     createServer()) {

            server.start();

            HttpResponse<String> response =
                    sendGet(
                            server,
                            "/api/health"
                    );

            assertEquals(
                    200,
                    response.statusCode()
            );

            JsonNode body =
                    objectMapper.readTree(
                            response.body()
                    );

            assertEquals(
                    "UP",
                    body.get("status").asText()
            );
        }
    }

    @Test
    void returnMonitoringStatus()
            throws Exception {

        try (OrderApiServer server =
                     createServer()) {

            server.start();

            HttpResponse<String> response =
                    sendGet(
                            server,
                            "/api/monitoring"
                    );

            assertEquals(
                    200,
                    response.statusCode()
            );

            JsonNode body =
                    objectMapper.readTree(
                            response.body()
                    );

            assertEquals(
                    "RUNNING",
                    body.get(
                            "applicationStatus"
                    ).asText()
            );

            assertEquals(
                    63,
                    body.path("orderDatabase")
                            .path("totalCount")
                            .asLong()
            );

            assertEquals(
                    0,
                    body.path("shipmentDatabase")
                            .path("totalCount")
                            .asLong()
            );

            assertFalse(
                    body.path(
                            "receiptSchedulerRunning"
                    ).asBoolean()
            );
        }
    }

    @Test
    void returnRecordedMetrics()
            throws Exception {

        metrics.recordExecution(
                IntegrationType.ORDER,
                63,
                7,
                0,
                100
        );

        try (OrderApiServer server =
                     createServer()) {

            server.start();

            HttpResponse<String> response =
                    sendGet(
                            server,
                            "/api/monitoring"
                    );

            JsonNode body =
                    objectMapper.readTree(
                            response.body()
                    );

            JsonNode order =
                    body.path("metrics")
                            .path("order");

            assertEquals(
                    1,
                    order.path("executionCount")
                            .asLong()
            );

            assertEquals(
                    63,
                    order.path("successCount")
                            .asLong()
            );

            assertEquals(
                    7,
                    order.path("failureCount")
                            .asLong()
            );

            assertEquals(
                    90.0,
                    order.path("successRate")
                            .asDouble(),
                    0.001
            );

            assertTrue(
                    order.path("lastExecutedAt")
                            .isTextual()
            );
        }
    }

    @Test
    void returnNullRateWhenNoItemsProcessed()
            throws Exception {

        try (OrderApiServer server =
                     createServer()) {

            server.start();

            HttpResponse<String> response =
                    sendGet(
                            server,
                            "/api/monitoring"
                    );

            JsonNode body =
                    objectMapper.readTree(
                            response.body()
                    );

            assertTrue(
                    body.path("metrics")
                            .path("order")
                            .path("successRate")
                            .isNull()
            );
        }
    }

    @Test
    void rejectPostToMonitoringApi()
            throws Exception {

        try (OrderApiServer server =
                     createServer()) {

            server.start();

            HttpRequest request =
                    HttpRequest.newBuilder(
                                    URI.create(
                                            baseUrl(server)
                                                    + "/api/monitoring"
                                    )
                            )
                            .timeout(
                                    Duration.ofSeconds(5)
                            )
                            .POST(
                                    HttpRequest.BodyPublishers
                                            .noBody()
                            )
                            .build();

            HttpResponse<String> response =
                    client.send(
                            request,
                            HttpResponse.BodyHandlers
                                    .ofString()
                    );

            assertEquals(
                    405,
                    response.statusCode()
            );
        }
    }

    @Test
    void rejectUnknownMonitoringPath()
            throws Exception {

        try (OrderApiServer server =
                     createServer()) {

            server.start();

            HttpResponse<String> response =
                    sendGet(
                            server,
                            "/api/monitoring/unknown"
                    );

            assertEquals(
                    404,
                    response.statusCode()
            );
        }
    }

    @Test
    void returnDegradedDatabaseStatus()
            throws Exception {

        try (OrderApiServer server =
                     new OrderApiServer(
                             0,
                             new OrderService(),
                             null,
                             metrics,
                             () -> new MonitoringResponse(
                                     "DEGRADED",
                                     DatabaseStatus.unavailable(),
                                     DatabaseStatus.available(
                                             0,
                                             Map.of()
                                     ),
                                     false,
                                     false,
                                     metrics.snapshotAll()
                             )
                     )) {

            server.start();

            HttpResponse<String> response =
                    sendGet(
                            server,
                            "/api/monitoring"
                    );

            assertEquals(
                    200,
                    response.statusCode()
            );

            JsonNode body =
                    objectMapper.readTree(
                            response.body()
                    );

            assertEquals(
                    "DEGRADED",
                    body.path("applicationStatus")
                            .asText()
            );

            assertFalse(
                    body.path("orderDatabase")
                            .path("available")
                            .asBoolean()
            );

            assertTrue(
                    body.path("orderDatabase")
                            .path("totalCount")
                            .isNull()
            );
        }
    }

    private OrderApiServer createServer()
            throws Exception {

        return new OrderApiServer(
                0,
                new OrderService(),
                null,
                metrics,
                () -> new MonitoringResponse(
                        "RUNNING",
                        DatabaseStatus.available(
                                63,
                                Map.of(
                                        "RECEIVED", 63L,
                                        "RECEIPT_UPLOADED", 0L,
                                        "SHIPPED", 0L
                                )
                        ),
                        DatabaseStatus.available(
                                0,
                                Map.of()
                        ),
                        false,
                        false,
                        metrics.snapshotAll()
                )
        );
    }

    private HttpResponse<String> sendGet(
            OrderApiServer server,
            String path
    ) throws Exception {

        HttpRequest request =
                HttpRequest.newBuilder(
                                URI.create(
                                        baseUrl(server) + path
                                )
                        )
                        .timeout(
                                Duration.ofSeconds(5)
                        )
                        .GET()
                        .build();

        return client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }

    private String baseUrl(
            OrderApiServer server
    ) {

        return "http://127.0.0.1:"
                + server.getPort();
    }
}