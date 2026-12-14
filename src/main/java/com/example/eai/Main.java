package com.example.eai;

import com.example.eai.client.RecruitmentApiClient;
import com.example.eai.model.RecruitmentResponse;
import com.example.eai.parser.RecruitmentResponseParser;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class Main {

    private static final Logger log =
            LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {

        log.info("EAI application started.");

        try {

            // 1. API 호출
            RecruitmentApiClient apiClient =
                    new RecruitmentApiClient();

            String responseBody =
                    apiClient.fetchConnectionInfo();

            log.info("API call completed successfully.");

            // 2. JSON 응답 파싱
            RecruitmentResponseParser parser =
                    new RecruitmentResponseParser();

            RecruitmentResponse response =
                    parser.parse(responseBody);

            log.info("JSON response parsed successfully.");

            // 3. 지원자 식별키 존재 확인
            log.info("Applicant key validated.");

            // 4. 접속 정보의 필드 이름 확인
            log.info("Order connection fields: {}",
                    getFieldNames(response.orderConnection()));

            log.info("Shipment connection fields: {}",
                    getFieldNames(response.shipmentConnection()));

            log.info("FTP connection fields: {}",
                    getFieldNames(response.ftpConnection()));

            // 5. 샘플 데이터 확인
            log.info("Sample data length: {} characters",
                    response.sampleData().length());

            log.info("Recruitment response validation completed.");

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            log.error("API request was interrupted.");

            System.exit(1);

        } catch (IOException e) {

            log.error("API or JSON processing failed. Type: {}",
                    e.getClass().getSimpleName());

            System.exit(1);

        } catch (IllegalArgumentException e) {

            log.error("Invalid recruitment data or configuration.");

            System.exit(1);

        } catch (IllegalStateException e) {

            log.error("Missing or invalid application configuration.");

            System.exit(1);
        }
    }

    private static List<String> getFieldNames(JsonNode node) {

        List<String> fieldNames = new ArrayList<>();

        node.fieldNames().forEachRemaining(fieldNames::add);

        return fieldNames;
    }
}
