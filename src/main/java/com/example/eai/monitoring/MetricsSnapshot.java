package com.example.eai.monitoring;

import java.time.Instant;

public record MetricsSnapshot(
        long executionCount,
        long executionFailureCount,
        long successCount,
        long failureCount,
        long skippedCount,
        long totalDurationMillis,
        long lastDurationMillis,
        long maxDurationMillis,
        double averageDurationMillis,
        Instant lastExecutedAt
) {

    public long processedCount() {

        return successCount + failureCount;
    }

    public double successRate() {

        long total = processedCount();

        if (total == 0) {
            return 0.0;
        }

        return successCount * 100.0 / total;
    }

    public boolean hasProcessedItems() {

        return processedCount() > 0;
    }
}