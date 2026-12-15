package com.example.eai.api;

import com.example.eai.monitoring.IntegrationMetricsSnapshot;
import com.example.eai.monitoring.MetricsSnapshot;
import com.example.eai.monitoring.MonitoringResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

public class MonitoringHandler implements HttpHandler {

    private static final Logger log =
            LoggerFactory.getLogger(
                    MonitoringHandler.class
            );

    private final Supplier<MonitoringResponse>
            monitorSupplier;

    private final ObjectMapper objectMapper =
            new ObjectMapper();

    public MonitoringHandler(
            Supplier<MonitoringResponse> monitorSupplier
    ) {

        this.monitorSupplier =
                Objects.requireNonNull(
                        monitorSupplier
                );
    }

    @Override
    public void handle(HttpExchange exchange)
            throws IOException {

        try (exchange) {

            if (!"/api/monitoring".equals(
                    exchange.getRequestURI().getPath()
            )) {

                sendJson(
                        exchange,
                        404,
                        Map.of(
                                "error",
                                "NOT_FOUND"
                        )
                );

                return;
            }

            if (!"GET".equals(
                    exchange.getRequestMethod()
            )) {

                exchange.getResponseHeaders()
                        .set("Allow", "GET");

                sendJson(
                        exchange,
                        405,
                        Map.of(
                                "error",
                                "METHOD_NOT_ALLOWED"
                        )
                );

                return;
            }

            Map<String, Object> responseBody;

            try {

                MonitoringResponse response =
                        monitorSupplier.get();

                responseBody =
                        convertResponse(response);

            } catch (RuntimeException e) {

                log.error(
                        "Monitoring request failed. Type: {}",
                        e.getClass().getSimpleName()
                );

                sendJson(
                        exchange,
                        500,
                        Map.of(
                                "error",
                                "MONITORING_FAILED"
                        )
                );

                return;
            }

            sendJson(
                    exchange,
                    200,
                    responseBody
            );
        }
    }

    private Map<String, Object> convertResponse(
            MonitoringResponse response
    ) {

        Map<String, Object> result =
                new LinkedHashMap<>();

        result.put(
                "applicationStatus",
                response.applicationStatus()
        );

        result.put(
                "orderDatabase",
                response.orderDatabase()
        );

        result.put(
                "shipmentDatabase",
                response.shipmentDatabase()
        );

        result.put(
                "receiptSchedulerRunning",
                response.receiptSchedulerRunning()
        );

        result.put(
                "shipmentSchedulerRunning",
                response.shipmentSchedulerRunning()
        );

        IntegrationMetricsSnapshot metrics =
                response.metrics();

        Map<String, Object> metricData =
                new LinkedHashMap<>();

        metricData.put(
                "startedAt",
                metrics.startedAt().toString()
        );

        metricData.put(
                "collectedAt",
                metrics.collectedAt().toString()
        );

        metricData.put(
                "uptimeSeconds",
                metrics.uptimeSeconds()
        );

        metricData.put(
                "order",
                convertMetrics(metrics.order())
        );

        metricData.put(
                "receipt",
                convertMetrics(metrics.receipt())
        );

        metricData.put(
                "shipment",
                convertMetrics(metrics.shipment())
        );

        result.put(
                "metrics",
                metricData
        );

        return result;
    }

    private Map<String, Object> convertMetrics(
            MetricsSnapshot snapshot
    ) {

        Map<String, Object> result =
                new LinkedHashMap<>();

        result.put(
                "executionCount",
                snapshot.executionCount()
        );

        result.put(
                "executionFailureCount",
                snapshot.executionFailureCount()
        );

        result.put(
                "successCount",
                snapshot.successCount()
        );

        result.put(
                "failureCount",
                snapshot.failureCount()
        );

        result.put(
                "skippedCount",
                snapshot.skippedCount()
        );

        result.put(
                "processedCount",
                snapshot.processedCount()
        );

        result.put(
                "successRate",
                snapshot.hasProcessedItems()
                        ? snapshot.successRate()
                        : null
        );

        result.put(
                "totalDurationMillis",
                snapshot.totalDurationMillis()
        );

        result.put(
                "lastDurationMillis",
                snapshot.lastDurationMillis()
        );

        result.put(
                "maxDurationMillis",
                snapshot.maxDurationMillis()
        );

        result.put(
                "averageDurationMillis",
                snapshot.averageDurationMillis()
        );

        result.put(
                "lastExecutedAt",
                snapshot.lastExecutedAt() == null
                        ? null
                        : snapshot.lastExecutedAt()
                        .toString()
        );

        return result;
    }

    private void sendJson(
            HttpExchange exchange,
            int statusCode,
            Object response
    ) throws IOException {

        byte[] body =
                objectMapper
                        .writerWithDefaultPrettyPrinter()
                        .writeValueAsBytes(response);

        exchange.getResponseHeaders().set(
                "Content-Type",
                "application/json; charset=UTF-8"
        );

        exchange.getResponseHeaders().set(
                "Cache-Control",
                "no-store"
        );

        exchange.sendResponseHeaders(
                statusCode,
                body.length
        );

        exchange.getResponseBody().write(body);
    }
}