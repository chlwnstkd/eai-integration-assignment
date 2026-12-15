package com.example.eai.bootstrap;

import com.example.eai.client.RecruitmentApiClient;
import com.example.eai.config.AppConfig;
import com.example.eai.crypto.AesDecryptor;
import com.example.eai.crypto.ConnectionInfoDecryptor;
import com.example.eai.decoder.SampleDataDecoder;
import com.example.eai.model.ConnectionInfo;
import com.example.eai.model.DatabaseConnectionInfo;
import com.example.eai.model.RecruitmentResponse;
import com.example.eai.parser.RecruitmentResponseParser;
import com.example.eai.parser.XmlNormalizer;
import com.example.eai.parser.XmlStructureInspector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.SAXException;

import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Map;

public class ApplicationInitializer {

    private static final Logger log =
            LoggerFactory.getLogger(
                    ApplicationInitializer.class
            );

    public ApplicationContext initialize()
            throws IOException,
            InterruptedException,
            GeneralSecurityException,
            ParserConfigurationException,
            SAXException {

        log.info("Application initialization started.");

        // 1. 제공 API 호출
        RecruitmentApiClient apiClient =
                new RecruitmentApiClient();

        String responseBody =
                apiClient.fetchConnectionInfo();

        // 2. JSON 응답 파싱
        RecruitmentResponseParser responseParser =
                new RecruitmentResponseParser();

        RecruitmentResponse response =
                responseParser.parse(responseBody);

        log.info("Recruitment response parsed.");

        // 3. AES 복호화 객체 생성
        AesDecryptor aesDecryptor =
                new AesDecryptor(
                        AppConfig.getApplicantPhone()
                );

        // 4. 접속 정보 복호화
        ConnectionInfoDecryptor connectionDecryptor =
                new ConnectionInfoDecryptor(
                        aesDecryptor
                );

        ConnectionInfo connectionInfo =
                connectionDecryptor.decrypt(response);

        log.info("Connection info decrypted.");

        // 5. 접속 정보 검증
        validateConnectionInfo(connectionInfo);

        log.info("Connection info validated.");

        // 6. 샘플 데이터 디코딩
        SampleDataDecoder sampleDataDecoder =
                new SampleDataDecoder();

        String sampleXml =
                sampleDataDecoder.decode(
                        response.sampleData()
                );

        log.info("Sample XML decoded.");

        // 7. XML 구조 정규화
        XmlNormalizer normalizer =
                new XmlNormalizer();

        String normalizedXml =
                normalizer.normalize(sampleXml);

        log.info("Sample XML normalized.");

        // 8. XML 구조 분석
        XmlStructureInspector inspector =
                new XmlStructureInspector();

        Map<String, Integer> structure =
                inspector.inspect(normalizedXml);

        validateSampleStructure(structure);

        log.info("Sample header count: {}",
                structure.get("/ROOT/HEADER"));

        log.info("Sample item count: {}",
                structure.get("/ROOT/ITEM"));

        // 9. 초기화 결과 반환
        ApplicationContext context =
                new ApplicationContext(
                        connectionInfo,
                        normalizedXml
                );

        log.info("Application initialization completed.");

        return context;
    }

    private void validateConnectionInfo(
            ConnectionInfo connectionInfo
    ) {

        validateDatabase(
                connectionInfo.orderDatabase(),
                "ORDER_TB"
        );

        validateDatabase(
                connectionInfo.shipmentDatabase(),
                "SHIPMENT_TB"
        );
    }

    private void validateDatabase(
            DatabaseConnectionInfo databaseInfo,
            String expectedTable
    ) {

        if (!expectedTable.equals(databaseInfo.table())) {
            throw new IllegalStateException(
                    "Unexpected database table: "
                            + expectedTable
            );
        }

        if (!databaseInfo.url()
                .startsWith("jdbc:oracle:")) {

            throw new IllegalStateException(
                    "Invalid Oracle JDBC URL format."
            );
        }
    }

    private void validateSampleStructure(
            Map<String, Integer> structure
    ) {

        int headerCount =
                structure.getOrDefault(
                        "/ROOT/HEADER", 0
                );

        int itemCount =
                structure.getOrDefault(
                        "/ROOT/ITEM", 0
                );

        if (headerCount == 0) {
            throw new IllegalStateException(
                    "Sample XML contains no HEADER elements."
            );
        }

        if (itemCount == 0) {
            throw new IllegalStateException(
                    "Sample XML contains no ITEM elements."
            );
        }
    }
}