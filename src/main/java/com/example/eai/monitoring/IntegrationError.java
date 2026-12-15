package com.example.eai.monitoring;

import java.time.Instant;
import java.util.Objects;

public record IntegrationError(
        String orderId,
        IntegrationType integrationType,
        String stage,
        String errorCode,
        String occurredAt
) {

    public IntegrationError {

        if (orderId != null
                && !orderId.matches("[A-Z][0-9]{3}")) {

            throw new IllegalArgumentException(
                    "Invalid order ID."
            );
        }

        Objects.requireNonNull(integrationType);

        validateCode(stage);

        validateCode(errorCode);

        Objects.requireNonNull(occurredAt);

        Instant.parse(occurredAt);
    }

    public static IntegrationError create(
            String orderId,
            IntegrationType integrationType,
            String stage,
            String errorCode
    ) {

        return new IntegrationError(
                orderId,
                integrationType,
                stage,
                errorCode,
                Instant.now().toString()
        );
    }

    private static void validateCode(String value) {

        if (value == null
                || !value.matches("[A-Z0-9_]{1,100}")) {

            throw new IllegalArgumentException(
                    "Invalid error information."
            );
        }
    }
}