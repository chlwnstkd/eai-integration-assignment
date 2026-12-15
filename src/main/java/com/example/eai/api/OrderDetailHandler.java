package com.example.eai.api;

import com.example.eai.monitoring.OrderDetailResponse;
import com.example.eai.monitoring.OrderDetailService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class OrderDetailHandler implements HttpHandler {

    private static final Logger log =
            LoggerFactory.getLogger(
                    OrderDetailHandler.class
            );

    private final OrderDetailService service;

    private final ObjectMapper objectMapper =
            new ObjectMapper();

    public OrderDetailHandler(
            OrderDetailService service
    ) {

        this.service =
                Objects.requireNonNull(service);
    }

    @Override
    public void handle(HttpExchange exchange)
            throws IOException {

        try (exchange) {

            String path =
                    exchange.getRequestURI().getPath();

            if (!path.matches(
                    "/api/orders/[A-Z][0-9]{3}"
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

            String orderId =
                    path.substring(
                            "/api/orders/".length()
                    );

            Optional<OrderDetailResponse> result;

            try {

                result =
                        service.findByOrderId(orderId);

            } catch (SQLException | IOException e) {

                log.warn(
                        "Order detail lookup unavailable. OrderId: {}, Type: {}",
                        orderId,
                        e.getClass().getSimpleName()
                );

                sendJson(
                        exchange,
                        503,
                        Map.of(
                                "error",
                                "ORDER_DETAIL_UNAVAILABLE"
                        )
                );

                return;

            } catch (RuntimeException e) {

                log.error(
                        "Order detail lookup failed. OrderId: {}, Type: {}",
                        orderId,
                        e.getClass().getSimpleName()
                );

                sendJson(
                        exchange,
                        500,
                        Map.of(
                                "error",
                                "ORDER_DETAIL_FAILED"
                        )
                );

                return;
            }

            if (result.isEmpty()) {

                sendJson(
                        exchange,
                        404,
                        Map.of(
                                "error",
                                "ORDER_NOT_FOUND"
                        )
                );

                return;
            }

            sendJson(
                    exchange,
                    200,
                    result.get()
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