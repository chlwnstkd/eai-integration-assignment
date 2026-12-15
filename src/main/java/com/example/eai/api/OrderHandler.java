package com.example.eai.api;

import com.example.eai.model.OrderApiResponse;
import com.example.eai.model.OrderMappingResult;
import com.example.eai.service.OrderService;
import com.example.eai.model.Order;
import com.example.eai.repository.OrderRepository;
import com.example.eai.monitoring.IntegrationMetrics;
import com.example.eai.monitoring.IntegrationType;


import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.SAXException;

import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

public class OrderHandler implements HttpHandler {

    private static final Logger log =
            LoggerFactory.getLogger(OrderHandler.class);

    private static final int MAX_BODY_SIZE =
            1024 * 1024;

    private final OrderService orderService;

    private final OrderRepository orderRepository;

    private final IntegrationMetrics metrics;

    private final ObjectMapper objectMapper =
            new ObjectMapper();

    public OrderHandler(
            OrderService orderService
    ) {

        this(
                orderService,
                null,
                new IntegrationMetrics()
        );
    }

    public OrderHandler(
            OrderService orderService,
            OrderRepository orderRepository
    ) {

        this(
                orderService,
                orderRepository,
                new IntegrationMetrics()
        );
    }

    public OrderHandler(
            OrderService orderService,
            OrderRepository orderRepository,
            IntegrationMetrics metrics
    ) {

        this.orderService =
                Objects.requireNonNull(orderService);

        this.orderRepository = orderRepository;

        this.metrics =
                Objects.requireNonNull(metrics);
    }

    @Override
    public void handle(HttpExchange exchange)
            throws IOException {

        long startTime = System.nanoTime();

        try (exchange) {

            // 1. 요청 경로 검증
            if (!"/api/orders".equals(
                    exchange.getRequestURI().getPath()
            )) {

                sendJson(exchange, 404,
                        Map.of("message", "Not found."));

                return;
            }

            // 2. HTTP Method 검증
            if (!"POST".equalsIgnoreCase(
                    exchange.getRequestMethod()
            )) {

                exchange.getResponseHeaders()
                        .set("Allow", "POST");

                sendJson(exchange, 405,
                        Map.of("message",
                                "Only POST is allowed."));

                return;
            }

            // 3. Content-Type 및 인코딩 검증
            Charset charset;

            try {

                charset = resolveCharset(
                        exchange.getRequestHeaders()
                                .getFirst("Content-Type")
                );

            } catch (IllegalArgumentException e) {

                sendJson(exchange, 415,
                        Map.of("message",
                                "Unsupported content type or charset."));

                return;
            }

            // 4. HTTP 요청 Body 읽기
            byte[] body;

            try (InputStream input =
                         exchange.getRequestBody()) {

                body = input.readNBytes(
                        MAX_BODY_SIZE + 1
                );
            }

            if (body.length > MAX_BODY_SIZE) {

                sendJson(exchange, 413,
                        Map.of("message",
                                "Request body is too large."));

                return;
            }

            // 5. 요청 데이터 문자 변환
            String xml;

            try {

                xml = charset.newDecoder()
                        .onMalformedInput(
                                CodingErrorAction.REPORT)
                        .onUnmappableCharacter(
                                CodingErrorAction.REPORT)
                        .decode(ByteBuffer.wrap(body))
                        .toString();

            } catch (CharacterCodingException e) {

                sendJson(exchange, 400,
                        Map.of("message",
                                "Invalid character encoding."));

                return;
            }

            if (xml.isBlank()) {

                sendJson(exchange, 400,
                        Map.of("message",
                                "XML body is required."));

                return;
            }

            log.info("Order API request received.");

            OrderMappingResult result;

            // 6. 주문 업무 처리
            try {

                result = orderService.process(xml);

            } catch (SAXException |
                     IllegalArgumentException e) {

                log.warn("Invalid order XML or data.");

                sendJson(exchange, 400,
                        Map.of("message",
                                "Invalid order XML or data."));

                return;

            } catch (ParserConfigurationException |
                     IOException |
                     RuntimeException e) {

                log.error(
                        "Order processing failed. Type: {}",
                        e.getClass().getSimpleName()
                );

                sendJson(exchange, 500,
                        Map.of("message",
                                "Internal processing error."));

                return;
            }

            // 7. 정상 주문 데이터 DB 저장
            List<Order> savedOrders = List.of();

            if (orderRepository != null
                    && result.successCount() > 0) {

                try {

                    savedOrders = orderService.saveOrders(
                            result,
                            orderRepository
                    );

                    log.info("Order database save completed. Count: {}",
                            savedOrders.size());

                } catch (SQLException | RuntimeException e) {

                    metrics.recordExecutionFailure(
                            IntegrationType.ORDER,
                            elapsedMillis(startTime)
                    );

                    log.error(
                            "Order database save failed. Type: {}",
                            e.getClass().getSimpleName()
                    );

                    sendJson(
                            exchange,
                            500,
                            Map.of(
                                    "status", "FAILED",
                                    "message", "Order database save failed."
                            )
                    );

                    return;
                }
            }

            if (orderRepository != null) {

                metrics.recordExecution(
                        IntegrationType.ORDER,
                        savedOrders.size(),
                        result.failureCount(),
                        0,
                        elapsedMillis(startTime)
                );
            }

            // 8. API 응답 객체 생성
            OrderApiResponse response =
                    OrderApiResponse.from(
                            result,
                            savedOrders
                    );

            int statusCode =
                    result.successCount() == 0 ? 422 : 200;

            // 8. JSON 응답 전송
            sendJson(
                    exchange,
                    statusCode,
                    response
            );

            log.info(
                    "Order API request completed. Status: {}",
                    statusCode
            );
        }
    }

    private Charset resolveCharset(
            String contentType
    ) {

        if (contentType == null) {

            throw new IllegalArgumentException();
        }

        String[] parts = contentType.split(";");

        String mediaType =
                parts[0].strip()
                        .toLowerCase(Locale.ROOT);

        if (!"application/xml".equals(mediaType)
                && !"text/xml".equals(mediaType)) {

            throw new IllegalArgumentException();
        }

        Charset charset = StandardCharsets.UTF_8;

        for (int i = 1; i < parts.length; i++) {

            String parameter = parts[i].strip();

            String[] pair = parameter.split("=", 2);

            if (pair.length == 2
                    && "charset".equalsIgnoreCase(
                    pair[0].strip())) {

                String value =
                        pair[1].strip()
                                .replace("\"", "");

                charset = Charset.forName(value);
            }
        }

        if (!charset.equals(StandardCharsets.UTF_8)
                && !charset.equals(
                Charset.forName("EUC-KR"))) {

            throw new IllegalArgumentException();
        }

        return charset;
    }

    private void sendJson(
            HttpExchange exchange,
            int statusCode,
            Object response
    ) throws IOException {

        byte[] responseBytes =
                objectMapper.writeValueAsBytes(response);

        exchange.getResponseHeaders().set(
                "Content-Type",
                "application/json; charset=UTF-8"
        );

        exchange.sendResponseHeaders(
                statusCode,
                responseBytes.length
        );

        try (OutputStream output =
                     exchange.getResponseBody()) {

            output.write(responseBytes);
        }
    }
    private long elapsedMillis(long startTime) {

        return TimeUnit.NANOSECONDS.toMillis(
                System.nanoTime() - startTime
        );
    }
}