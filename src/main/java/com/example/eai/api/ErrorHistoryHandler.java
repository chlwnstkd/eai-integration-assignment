package com.example.eai.api;

import com.example.eai.model.ReceiptTransferHistory;
import com.example.eai.monitoring.IntegrationError;
import com.example.eai.monitoring.IntegrationErrorHistory;
import com.example.eai.repository.ReceiptHistoryRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class ErrorHistoryHandler implements HttpHandler {

    private static final Logger log =
            LoggerFactory.getLogger(
                    ErrorHistoryHandler.class
            );

    private final IntegrationErrorHistory errorHistory;

    private final ReceiptHistoryRepository
            receiptHistoryRepository;

    private final ObjectMapper objectMapper =
            new ObjectMapper();

    public ErrorHistoryHandler(
            IntegrationErrorHistory errorHistory,
            ReceiptHistoryRepository receiptHistoryRepository
    ) {

        this.errorHistory =
                Objects.requireNonNull(errorHistory);

        this.receiptHistoryRepository =
                Objects.requireNonNull(receiptHistoryRepository);
    }

    @Override
    public void handle(HttpExchange exchange)
            throws IOException {

        try (exchange) {

            if (!"/api/monitoring/errors".equals(
                    exchange.getRequestURI().getPath()
            )) {

                sendJson(
                        exchange,
                        404,
                        Map.of("error", "NOT_FOUND")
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

            List<IntegrationError> recentErrors =
                    errorHistory.findAll();

            Map<String, Object> response =
                    new LinkedHashMap<>();

            response.put(
                    "recentErrorCount",
                    recentErrors.size()
            );

            response.put(
                    "recentErrors",
                    recentErrors
            );

            int statusCode = 200;

            try {

                List<ReceiptTransferHistory> heldTransfers =
                        receiptHistoryRepository.findAll()
                                .stream()
                                .filter(history ->
                                        history.status()
                                                .requiresReview()
                                )
                                .toList();

                response.put(
                        "receiptHistoryAvailable",
                        true
                );

                response.put(
                        "heldTransferCount",
                        heldTransfers.size()
                );

                response.put(
                        "heldTransfers",
                        heldTransfers
                );

            } catch (IOException | RuntimeException e) {

                log.warn(
                        "Receipt history lookup failed. Type: {}",
                        e.getClass().getSimpleName()
                );

                response.put(
                        "receiptHistoryAvailable",
                        false
                );

                response.put(
                        "heldTransferCount",
                        null
                );

                response.put(
                        "heldTransfers",
                        null
                );

                response.put(
                        "errorCode",
                        "RECEIPT_HISTORY_UNAVAILABLE"
                );

                statusCode = 503;
            }

            sendJson(
                    exchange,
                    statusCode,
                    response
            );
        }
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