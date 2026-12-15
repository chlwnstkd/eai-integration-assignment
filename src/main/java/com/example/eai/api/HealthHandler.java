package com.example.eai.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class HealthHandler implements HttpHandler {

    @Override
    public void handle(HttpExchange exchange)
            throws IOException {

        try (exchange) {

            if (!"/api/health".equals(
                    exchange.getRequestURI().getPath()
            )) {

                sendJson(
                        exchange,
                        404,
                        "{\"error\":\"NOT_FOUND\"}"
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
                        "{\"error\":\"METHOD_NOT_ALLOWED\"}"
                );

                return;
            }

            sendJson(
                    exchange,
                    200,
                    "{\"status\":\"UP\"}"
            );
        }
    }

    private void sendJson(
            HttpExchange exchange,
            int statusCode,
            String json
    ) throws IOException {

        byte[] response =
                json.getBytes(
                        StandardCharsets.UTF_8
                );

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
                response.length
        );

        exchange.getResponseBody()
                .write(response);
    }
}