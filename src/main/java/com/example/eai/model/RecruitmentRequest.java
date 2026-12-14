package com.example.eai.model;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RecruitmentRequest(

        @JsonProperty("NAME")
        String name,

        @JsonProperty("PHONE_NUMBER")
        String phoneNumber,

        @JsonProperty("E_MAIL")
        String email

) {
}
