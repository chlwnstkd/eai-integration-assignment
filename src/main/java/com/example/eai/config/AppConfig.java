
package com.example.eai.config;

public class AppConfig {

    private AppConfig() {
    }

    public static String getApplicantName() {
        return getRequiredEnv("EAI_APPLICANT_NAME");
    }

    public static String getApplicantPhone() {
        return getRequiredEnv("EAI_APPLICANT_PHONE");
    }

    public static String getApplicantEmail() {
        return getRequiredEnv("EAI_APPLICANT_EMAIL");
    }

    public static String getApiUsername() {
        return getRequiredEnv("EAI_API_USERNAME");
    }

    public static String getApiPassword() {
        return getRequiredEnv("EAI_API_PASSWORD");
    }

    // 이번 단계에서 추가
    public static String getApiUrl() {
        return getRequiredEnv("EAI_API_URL");
    }

    private static String getRequiredEnv(String key) {

        String value = System.getenv(key);

        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "Missing required environment variable: " + key
            );
        }

        return value;
    }
}
