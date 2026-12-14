package com.example.eai.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

public record RecruitmentResponse(

        @JsonProperty("APPLICANT_KEY")
        String applicantKey,

        @JsonProperty("ORDER_TB_CONN")
        JsonNode orderConnection,

        @JsonProperty("SHIPMENT_TB_CONN")
        JsonNode shipmentConnection,

        @JsonProperty("FTP_CONN")
        JsonNode ftpConnection,

        @JsonProperty("SAMPLE_DATA")
        String sampleData

) {
}
