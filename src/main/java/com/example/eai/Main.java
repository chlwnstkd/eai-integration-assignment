package com.example.eai;

import com.example.eai.client.RecruitmentApiClient;
import com.example.eai.config.AppConfig;
import com.example.eai.crypto.AesDecryptor;
import com.example.eai.crypto.ConnectionInfoDecryptor;
import com.example.eai.model.ConnectionInfo;
import com.example.eai.model.RecruitmentResponse;
import com.example.eai.parser.RecruitmentResponseParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.security.GeneralSecurityException;

public class Main {

    private static final Logger log =
            LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {

        log.info("EAI application started.");

        try {

            // 1. 제공 API 호출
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

            // 3. AES 복호화 객체 생성
            AesDecryptor aesDecryptor =
                    new AesDecryptor(
                            AppConfig.getApplicantPhone()
                    );

            log.info("AES-128 key initialized.");

            // 4. 접속 정보 복호화
            ConnectionInfoDecryptor decryptor =
                    new ConnectionInfoDecryptor(
                            aesDecryptor
                    );

            ConnectionInfo connectionInfo =
                    decryptor.decrypt(response);

            log.info("Order database info decrypted.");
            log.info("Shipment database info decrypted.");
            log.info("FTP connection info decrypted.");

            // 5. 복호화 결과 검증
            log.info("Order table validated: {}",
                    "ORDER_TB".equals(
                            connectionInfo.orderDatabase().table()
                    ));

            log.info("Shipment table validated: {}",
                    "SHIPMENT_TB".equals(
                            connectionInfo.shipmentDatabase().table()
                    ));

            log.info("Order URL is JDBC format: {}",
                    connectionInfo.orderDatabase()
                            .url().startsWith("jdbc:oracle:"));

            log.info("Shipment URL is JDBC format: {}",
                    connectionInfo.shipmentDatabase()
                            .url().startsWith("jdbc:oracle:"));

            log.info("Sample data length: {} characters",
                    response.sampleData().length());

            log.info("Connection info decryption completed.");

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            log.error("API request was interrupted.");

            System.exit(1);

        } catch (GeneralSecurityException e) {

            log.error("Connection info decryption failed: {}",
                    e.getMessage());

            System.exit(1);

        } catch (IOException e) {

            log.error("API or JSON processing failed. Type: {}",
                    e.getClass().getSimpleName());

            System.exit(1);

        } catch (IllegalArgumentException |
                 IllegalStateException e) {

            log.error("Invalid application configuration or data.");

            System.exit(1);
        }
    }
}
