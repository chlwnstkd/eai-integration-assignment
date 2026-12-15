package com.example.eai;

import com.example.eai.client.RecruitmentApiClient;
import com.example.eai.config.AppConfig;
import com.example.eai.crypto.AesDecryptor;
import com.example.eai.crypto.ConnectionInfoDecryptor;
import com.example.eai.decoder.SampleDataDecoder;
import com.example.eai.model.ConnectionInfo;
import com.example.eai.model.RecruitmentResponse;
import com.example.eai.parser.RecruitmentResponseParser;
import com.example.eai.parser.XmlNormalizer;
import com.example.eai.parser.XmlStructureInspector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.security.GeneralSecurityException;
import java.util.Map;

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

            // 3. AES 비밀키 생성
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

            // 5. 접속 정보 검증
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

            log.info("Connection info decryption completed.");

            // 6. Base64 및 EUC-KR 디코딩
            SampleDataDecoder decoder =
                    new SampleDataDecoder();

            String sampleXml =
                    decoder.decode(response.sampleData());

            log.info("Sample XML decoded successfully.");

            log.info("Encoded sample length: {}",
                    response.sampleData().length());

            log.info("Decoded XML length: {}",
                    sampleXml.length());

            // 7. XML 조각 정규화
            XmlNormalizer normalizer =
                    new XmlNormalizer();

            String normalizedXml =
                    normalizer.normalize(sampleXml);

            log.info("Sample XML normalized successfully.");

            // 8. XML 구조 분석
            XmlStructureInspector inspector =
                    new XmlStructureInspector();

            Map<String, Integer> structure =
                    inspector.inspect(normalizedXml);

            log.info("Sample XML structure:");

            structure.forEach(
                    (path, count) ->
                            log.info("{} -> count: {}",
                                    path,
                                    count)
            );

            log.info("Sample XML analysis completed.");

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            log.error("API request was interrupted.");

            System.exit(1);

        } catch (GeneralSecurityException e) {

            log.error("Connection info decryption failed: {}",
                    e.getMessage());

            System.exit(1);

        } catch (CharacterCodingException e) {

            log.error("Sample data character decoding failed.");

            System.exit(1);

        } catch (ParserConfigurationException e) {

            log.error("XML parser configuration failed.");

            System.exit(1);

        } catch (SAXParseException e) {

            log.error("Sample XML parsing failed.");

            log.error("Error line: {}",
                    e.getLineNumber());

            log.error("Error column: {}",
                    e.getColumnNumber());

            System.exit(1);

        } catch (SAXException e) {

            log.error("XML processing failed.");

            System.exit(1);

        } catch (IOException e) {

            log.error("API or data processing failed. Type: {}",
                    e.getClass().getSimpleName());

            System.exit(1);

        } catch (IllegalArgumentException |
                 IllegalStateException e) {

            log.error("Invalid application configuration or data.");

            System.exit(1);
        }
    }
}