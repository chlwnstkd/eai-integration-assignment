package com.example.eai.parser;

import com.example.eai.model.RecruitmentResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RecruitmentResponseParserTest {

    private final RecruitmentResponseParser parser =
            new RecruitmentResponseParser();

    @Test
    void parseValidResponse() throws Exception {

        String json = """
                {
                    "APPLICANT_KEY": "TEST_KEY",
                    "ORDER_TB_CONN": {
                        "host": "encrypted-test-value"
                    },
                    "SHIPMENT_TB_CONN": {
                        "host": "encrypted-test-value"
                    },
                    "FTP_CONN": {
                        "host": "encrypted-test-value"
                    },
                    "SAMPLE_DATA": "TEST_SAMPLE"
                }
                """;

        RecruitmentResponse response =
                parser.parse(json);

        assertEquals(
                "TEST_KEY",
                response.applicantKey()
        );

        assertTrue(
                response.orderConnection().isObject()
        );

        assertTrue(
                response.shipmentConnection().isObject()
        );

        assertTrue(
                response.ftpConnection().isObject()
        );

        assertEquals(
                "TEST_SAMPLE",
                response.sampleData()
        );
    }

    @Test
    void rejectMissingApplicantKey() {

        String json = """
                {
                    "ORDER_TB_CONN": {
                        "host": "test"
                    },
                    "SHIPMENT_TB_CONN": {
                        "host": "test"
                    },
                    "FTP_CONN": {
                        "host": "test"
                    },
                    "SAMPLE_DATA": "TEST_SAMPLE"
                }
                """;

        assertThrows(
                IllegalArgumentException.class,
                () -> parser.parse(json)
        );
    }

    @Test
    void rejectEmptyResponse() {

        assertThrows(
                IllegalArgumentException.class,
                () -> parser.parse("")
        );
    }

    @Test
    void rejectMalformedJson() {

        String json = "{invalid json}";

        assertThrows(
                JsonProcessingException.class,
                () -> parser.parse(json)
        );
    }

    @Test
    void rejectInvalidConnectionObject() {

        String json = """
                {
                    "APPLICANT_KEY": "TEST_KEY",
                    "ORDER_TB_CONN": {},
                    "SHIPMENT_TB_CONN": {
                        "host": "test"
                    },
                    "FTP_CONN": {
                        "host": "test"
                    },
                    "SAMPLE_DATA": "TEST_SAMPLE"
                }
                """;

        assertThrows(
                IllegalArgumentException.class,
                () -> parser.parse(json)
        );
    }
}
