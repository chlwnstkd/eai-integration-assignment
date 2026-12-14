package com.example.eai.client;

import com.example.eai.config.AppConfig;
import com.example.eai.model.RecruitmentRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

public class RecruitmentApiClient {

    private static final Logger log =
            LoggerFactory.getLogger(RecruitmentApiClient.class);

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public RecruitmentApiClient() {

        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        this.objectMapper = new ObjectMapper();
    }

    public String fetchConnectionInfo()
            throws IOException, InterruptedException {

        // 1. 요청 데이터 생성
        RecruitmentRequest requestData =
                new RecruitmentRequest(
                        AppConfig.getApplicantName(),
                        AppConfig.getApplicantPhone(),
                        AppConfig.getApplicantEmail()
                );

        // 2. Java 객체를 JSON 문자열로 변환
        String requestBody =
                objectMapper.writeValueAsString(requestData);

        // 3. Basic Authentication 헤더 생성
        String authorization = createAuthorizationHeader();

        // 4. API 주소 검증
        URI uri = URI.create(AppConfig.getApiUrl());

        if (!"https".equalsIgnoreCase(uri.getScheme())) {
            throw new IllegalStateException(
                    "Recruitment API requires HTTPS."
            );
        }

        // 5. HTTP 요청 생성
        HttpRequest request = HttpRequest.newBuilder()
                .uri(uri)
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type",
                        "application/json; charset=UTF-8")
                .header("Accept", "application/json")
                .header("Authorization", authorization)
                .POST(HttpRequest.BodyPublishers.ofString(
                        requestBody,
                        StandardCharsets.UTF_8
                ))
                .build();

        // 6. HTTP 요청 전송
        log.info("Sending recruitment API request.");

        HttpResponse<String> response =
                httpClient.send(
                        request,
                        HttpResponse.BodyHandlers.ofString(
                                StandardCharsets.UTF_8
                        )
                );

        // 7. 응답 상태 코드 확인
        int statusCode = response.statusCode();

        log.info("Recruitment API response status: {}",
                statusCode);

        if (statusCode < 200 || statusCode >= 300) {
            throw new IOException(
                    "Recruitment API request failed. HTTP status: "
                            + statusCode
            );
        }

        // 8. 응답 본문 검증
        String responseBody = response.body();

        if (responseBody == null || responseBody.isBlank()) {
            throw new IOException(
                    "Recruitment API returned an empty response."
            );
        }

        log.info("Recruitment API response received.");

        // 9. 응답 반환
        return responseBody;
    }

    private String createAuthorizationHeader() {

        String credentials =
                AppConfig.getApiUsername()
                        + ":"
                        + AppConfig.getApiPassword();

        String encodedCredentials =
                Base64.getEncoder().encodeToString(
                        credentials.getBytes(
                                StandardCharsets.UTF_8
                        )
                );

        return "Basic " + encodedCredentials;
    }
}
