package com.example.eai.model;

import java.time.Instant;
import java.util.Objects;

public record ReceiptTransferHistory(
        String orderId,
        ReceiptTransferStatus status,
        String reasonCode,
        String updatedAt
) {

    public ReceiptTransferHistory {

        if (orderId == null
                || !orderId.matches("[A-Z][0-9]{3}")) {

            throw new IllegalArgumentException(
                    "Invalid order ID."
            );
        }

        Objects.requireNonNull(status);

        if (reasonCode == null
                || !reasonCode.matches("[A-Z0-9_]{1,100}")) {

            throw new IllegalArgumentException(
                    "Invalid history reason code."
            );
        }

        Objects.requireNonNull(updatedAt);

        Instant.parse(updatedAt);
    }

    public static ReceiptTransferHistory create(
            String orderId,
            ReceiptTransferStatus status,
            String reasonCode
    ) {

        return new ReceiptTransferHistory(
                orderId,
                status,
                reasonCode,
                Instant.now().toString()
        );
    }
}