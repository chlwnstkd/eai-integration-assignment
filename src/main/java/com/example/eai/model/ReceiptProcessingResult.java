package com.example.eai.model;

public record ReceiptProcessingResult(
        int targetCount,
        int successCount,
        int failureCount,
        int skippedCount,
        int notProcessedCount
) {

    public ReceiptProcessingResult {

        if (targetCount < 0
                || successCount < 0
                || failureCount < 0
                || skippedCount < 0
                || notProcessedCount < 0) {

            throw new IllegalArgumentException(
                    "Processing counts cannot be negative."
            );
        }

        if (targetCount != successCount
                + failureCount
                + skippedCount
                + notProcessedCount) {

            throw new IllegalArgumentException(
                    "Receipt processing count mismatch."
            );
        }
    }

    public boolean hasFailures() {

        return failureCount > 0;
    }
}