package com.example.eai.parser;

import com.example.eai.model.RecruitmentResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

public class RecruitmentResponseParser {

    private final ObjectMapper objectMapper;

    public RecruitmentResponseParser() {
        this.objectMapper = new ObjectMapper();
    }

    public RecruitmentResponse parse(String responseBody)
            throws JsonProcessingException {

        if (responseBody == null || responseBody.isBlank()) {
            throw new IllegalArgumentException(
                    "Response body is empty."
            );
        }

        RecruitmentResponse response =
                objectMapper.readValue(
                        responseBody,
                        RecruitmentResponse.class
                );

        if (response == null) {
            throw new IllegalArgumentException(
                    "Response must not be null."
            );
        }

        validate(response);

        return response;
    }

    private void validate(RecruitmentResponse response) {

        validateText(
                response.applicantKey(),
                "APPLICANT_KEY"
        );

        validateObject(
                response.orderConnection(),
                "ORDER_TB_CONN"
        );

        validateObject(
                response.shipmentConnection(),
                "SHIPMENT_TB_CONN"
        );

        validateObject(
                response.ftpConnection(),
                "FTP_CONN"
        );

        validateText(
                response.sampleData(),
                "SAMPLE_DATA"
        );
    }

    private void validateText(
            String value,
            String fieldName
    ) {

        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    "Missing required field: " + fieldName
            );
        }
    }

    private void validateObject(
            JsonNode node,
            String fieldName
    ) {

        if (node == null
                || !node.isObject()
                || node.isEmpty()) {

            throw new IllegalArgumentException(
                    "Invalid connection object: " + fieldName
            );
        }
    }
}
