package com.example.eai.api;

import com.example.eai.service.OrderService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class OrderApiServerTest {

    private OrderApiServer server;

    private URI uri;

    private final HttpClient client =
            HttpClient.newHttpClient();

    private final ObjectMapper objectMapper =
            new ObjectMapper();

    private static final String HEADER = """
            <HEADER>
                <USER_ID>U001</USER_ID>
                <NAME>테스트고객</NAME>
                <ADDRESS>테스트 주소</ADDRESS>
            </HEADER>
            """;

    private static final String ITEM = """
            <ITEM>
                <USER_ID>U001</USER_ID>
                <ITEM_ID>I001</ITEM_ID>
                <ITEM_NAME>노트북</ITEM_NAME>
                <PRICE>10000</PRICE>
            </ITEM>
            """;

    @BeforeEach
    void setUp() throws Exception {

        server = new OrderApiServer(
                0,
                new OrderService()
        );

        server.start();

        uri = URI.create(
                "http://127.0.0.1:"
                        + server.getPort()
                        + "/api/orders"
        );
    }

    @AfterEach
    void tearDown() {

        if (server != null) {
            server.close();
        }
    }

    @Test
    void acceptValidOrderXml() throws Exception {

        HttpResponse<String> response =
                post(
                        HEADER + ITEM,
                        "application/xml; charset=UTF-8"
                );

        JsonNode json =
                objectMapper.readTree(response.body());

        assertEquals(200, response.statusCode());

        assertEquals(
                "SUCCESS",
                json.get("status").asText()
        );

        assertEquals(
                1,
                json.get("successCount").asInt()
        );
    }

    @Test
    void returnPartialSuccess() throws Exception {

        String unknownItem =
                ITEM.replace("U001", "U999")
                        .replace("I001", "I002");

        HttpResponse<String> response =
                post(
                        HEADER + ITEM + unknownItem,
                        "application/xml"
                );

        JsonNode json =
                objectMapper.readTree(response.body());

        assertEquals(200, response.statusCode());

        assertEquals(
                "PARTIAL_SUCCESS",
                json.get("status").asText()
        );

        assertEquals(
                1,
                json.get("successCount").asInt()
        );

        assertEquals(
                1,
                json.get("failureCount").asInt()
        );

        assertEquals(
                "CUSTOMER_NOT_FOUND",
                json.get("errors")
                        .get(0)
                        .get("errorCode")
                        .asText()
        );
    }

    @Test
    void rejectAllUnmatchedItems() throws Exception {

        HttpResponse<String> response =
                post(
                        HEADER + ITEM.replace("U001", "U999"),
                        "application/xml"
                );

        assertEquals(422, response.statusCode());
    }

    @Test
    void rejectGetRequest() throws Exception {

        HttpRequest request =
                HttpRequest.newBuilder(uri)
                        .timeout(Duration.ofSeconds(5))
                        .GET()
                        .build();

        HttpResponse<String> response =
                client.send(
                        request,
                        HttpResponse.BodyHandlers.ofString()
                );

        assertEquals(405, response.statusCode());
    }

    @Test
    void rejectMalformedXml() throws Exception {

        HttpResponse<String> response =
                post(
                        "<HEADER></ITEM>",
                        "application/xml"
                );

        assertEquals(400, response.statusCode());
    }

    @Test
    void rejectUnsupportedContentType() throws Exception {

        HttpResponse<String> response =
                post(
                        "{}",
                        "application/json"
                );

        assertEquals(415, response.statusCode());
    }

    @Test
    void rejectEmptyBody() throws Exception {

        HttpResponse<String> response =
                post("", "application/xml");

        assertEquals(400, response.statusCode());
    }

    @Test
    void rejectOversizedBody() throws Exception {

        String largeBody =
                "A".repeat(1024 * 1024 + 1);

        HttpResponse<String> response =
                post(largeBody, "application/xml");

        assertEquals(413, response.statusCode());
    }

    @Test
    void acceptEucKrRequest() throws Exception {

        byte[] bytes = (HEADER + ITEM)
                .getBytes(
                        java.nio.charset.Charset.forName("EUC-KR")
                );

        HttpRequest request =
                HttpRequest.newBuilder(uri)
                        .timeout(Duration.ofSeconds(5))
                        .header(
                                "Content-Type",
                                "application/xml; charset=EUC-KR"
                        )
                        .POST(
                                HttpRequest.BodyPublishers.ofByteArray(
                                        bytes
                                )
                        )
                        .build();

        HttpResponse<String> response =
                client.send(
                        request,
                        HttpResponse.BodyHandlers.ofString()
                );

        assertEquals(200, response.statusCode());
    }

    private HttpResponse<String> post(
            String body,
            String contentType
    ) throws Exception {

        HttpRequest request =
                HttpRequest.newBuilder(uri)
                        .timeout(Duration.ofSeconds(5))
                        .header("Content-Type", contentType)
                        .POST(
                                HttpRequest.BodyPublishers.ofString(
                                        body,
                                        StandardCharsets.UTF_8
                                )
                        )
                        .build();

        return client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }
}