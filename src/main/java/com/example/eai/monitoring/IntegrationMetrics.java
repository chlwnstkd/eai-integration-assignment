package com.example.eai.monitoring;

import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

public class IntegrationMetrics {

    private final Clock clock;

    private final Instant startedAt;

    private final long startedNanos;

    private final Map<IntegrationType, JobMetrics> metrics =
            new EnumMap<>(IntegrationType.class);

    public IntegrationMetrics() {

        this(Clock.systemUTC());
    }

    public IntegrationMetrics(Clock clock) {

        this.clock = Objects.requireNonNull(clock);

        this.startedAt = clock.instant();

        this.startedNanos = System.nanoTime();

        for (IntegrationType type : IntegrationType.values()) {

            metrics.put(
                    type,
                    new JobMetrics()
            );
        }
    }

    public synchronized void recordExecution(
            IntegrationType type,
            long successCount,
            long failureCount,
            long skippedCount,
            long durationMillis
    ) {

        validate(
                type,
                successCount,
                failureCount,
                skippedCount,
                durationMillis
        );

        JobMetrics jobMetrics = metrics.get(type);

        jobMetrics.executionCount++;

        jobMetrics.successCount += successCount;

        jobMetrics.failureCount += failureCount;

        jobMetrics.skippedCount += skippedCount;

        jobMetrics.recordDuration(
                durationMillis,
                clock.instant()
        );
    }

    public synchronized void recordExecutionFailure(
            IntegrationType type,
            long durationMillis
    ) {

        validate(
                type,
                0,
                0,
                0,
                durationMillis
        );

        JobMetrics jobMetrics = metrics.get(type);

        jobMetrics.executionCount++;

        jobMetrics.executionFailureCount++;

        jobMetrics.recordDuration(
                durationMillis,
                clock.instant()
        );
    }

    public synchronized MetricsSnapshot snapshot(
            IntegrationType type
    ) {

        Objects.requireNonNull(type);

        return metrics.get(type).snapshot();
    }

    public synchronized IntegrationMetricsSnapshot
    snapshotAll() {

        Instant collectedAt = clock.instant();

        long uptimeSeconds =
                TimeUnit.NANOSECONDS.toSeconds(
                        System.nanoTime() - startedNanos
                );

        return new IntegrationMetricsSnapshot(
                startedAt,
                collectedAt,
                uptimeSeconds,
                metrics.get(IntegrationType.ORDER).snapshot(),
                metrics.get(IntegrationType.RECEIPT).snapshot(),
                metrics.get(IntegrationType.SHIPMENT).snapshot()
        );
    }

    private void validate(
            IntegrationType type,
            long successCount,
            long failureCount,
            long skippedCount,
            long durationMillis
    ) {

        Objects.requireNonNull(type);

        if (successCount < 0
                || failureCount < 0
                || skippedCount < 0
                || durationMillis < 0) {

            throw new IllegalArgumentException(
                    "Metric values cannot be negative."
            );
        }
    }

    private static class JobMetrics {

        private long executionCount;

        private long executionFailureCount;

        private long successCount;

        private long failureCount;

        private long skippedCount;

        private long totalDurationMillis;

        private long lastDurationMillis;

        private long maxDurationMillis;

        private Instant lastExecutedAt;

        private void recordDuration(
                long durationMillis,
                Instant executedAt
        ) {

            totalDurationMillis += durationMillis;

            lastDurationMillis = durationMillis;

            maxDurationMillis = Math.max(
                    maxDurationMillis,
                    durationMillis
            );

            lastExecutedAt = executedAt;
        }

        private MetricsSnapshot snapshot() {

            double averageDurationMillis =
                    executionCount == 0
                            ? 0.0
                            : (double) totalDurationMillis
                            / executionCount;

            return new MetricsSnapshot(
                    executionCount,
                    executionFailureCount,
                    successCount,
                    failureCount,
                    skippedCount,
                    totalDurationMillis,
                    lastDurationMillis,
                    maxDurationMillis,
                    averageDurationMillis,
                    lastExecutedAt
            );
        }
    }
}