package com.example.eai.model;

public record ShipmentProcessingResult(
        int targetCount,
        int successCount,
        int failureCount,
        int createdCount,
        int reusedCount
) {

    public ShipmentProcessingResult {

        if (targetCount < 0
                || successCount < 0
                || failureCount < 0
                || createdCount < 0
                || reusedCount < 0) {

            throw new IllegalArgumentException(
                    "Processing counts cannot be negative."
            );
        }

        if (targetCount != successCount + failureCount) {

            throw new IllegalArgumentException(
                    "Processing count mismatch."
            );
        }

        if (createdCount + reusedCount < successCount
                || createdCount + reusedCount > targetCount) {

            throw new IllegalArgumentException(
                    "Shipment save count mismatch."
            );
        }
    }

    public boolean hasFailures() {

        return failureCount > 0;
    }
}