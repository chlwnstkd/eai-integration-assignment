package com.example.eai.monitoring;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class IntegrationMetricsTest {

    private final Instant fixedTime =
            Instant.parse("2026-12-15T12:00:00Z");

    private final IntegrationMetrics metrics =
            new IntegrationMetrics(
                    Clock.fixed(
                            fixedTime,
                            ZoneOffset.UTC
                    )
            );

    @Test
    void initializeAllMetricsWithZero() {

        for (IntegrationType type
                : IntegrationType.values()) {

            MetricsSnapshot snapshot =
                    metrics.snapshot(type);

            assertEquals(0, snapshot.executionCount());
            assertEquals(0, snapshot.successCount());
            assertEquals(0, snapshot.failureCount());
            assertEquals(0, snapshot.skippedCount());

            assertNull(snapshot.lastExecutedAt());
        }
    }

    @Test
    void recordSuccessfulExecution() {

        metrics.recordExecution(
                IntegrationType.ORDER,
                63,
                7,
                0,
                120
        );

        MetricsSnapshot snapshot =
                metrics.snapshot(
                        IntegrationType.ORDER
                );

        assertEquals(1, snapshot.executionCount());
        assertEquals(63, snapshot.successCount());
        assertEquals(7, snapshot.failureCount());
        assertEquals(70, snapshot.processedCount());

        assertEquals(
                90.0,
                snapshot.successRate(),
                0.001
        );
    }

    @Test
    void accumulateMultipleExecutions() {

        metrics.recordExecution(
                IntegrationType.ORDER,
                10,
                2,
                0,
                100
        );

        metrics.recordExecution(
                IntegrationType.ORDER,
                20,
                3,
                1,
                200
        );

        MetricsSnapshot snapshot =
                metrics.snapshot(
                        IntegrationType.ORDER
                );

        assertEquals(2, snapshot.executionCount());
        assertEquals(30, snapshot.successCount());
        assertEquals(5, snapshot.failureCount());
        assertEquals(1, snapshot.skippedCount());
    }

    @Test
    void calculateDurationMetrics() {

        metrics.recordExecution(
                IntegrationType.RECEIPT,
                1,
                0,
                0,
                100
        );

        metrics.recordExecution(
                IntegrationType.RECEIPT,
                1,
                0,
                0,
                300
        );

        metrics.recordExecution(
                IntegrationType.RECEIPT,
                1,
                0,
                0,
                200
        );

        MetricsSnapshot snapshot =
                metrics.snapshot(
                        IntegrationType.RECEIPT
                );

        assertEquals(
                600,
                snapshot.totalDurationMillis()
        );

        assertEquals(
                200,
                snapshot.lastDurationMillis()
        );

        assertEquals(
                300,
                snapshot.maxDurationMillis()
        );

        assertEquals(
                200.0,
                snapshot.averageDurationMillis(),
                0.001
        );
    }

    @Test
    void separateIntegrationTypes() {

        metrics.recordExecution(
                IntegrationType.ORDER,
                63,
                7,
                0,
                100
        );

        metrics.recordExecution(
                IntegrationType.SHIPMENT,
                20,
                0,
                0,
                500
        );

        assertEquals(
                63,
                metrics.snapshot(
                        IntegrationType.ORDER
                ).successCount()
        );

        assertEquals(
                0,
                metrics.snapshot(
                        IntegrationType.RECEIPT
                ).successCount()
        );

        assertEquals(
                20,
                metrics.snapshot(
                        IntegrationType.SHIPMENT
                ).successCount()
        );
    }

    @Test
    void recordExecutionFailureSeparately() {

        metrics.recordExecutionFailure(
                IntegrationType.RECEIPT,
                3000
        );

        MetricsSnapshot snapshot =
                metrics.snapshot(
                        IntegrationType.RECEIPT
                );

        assertEquals(1, snapshot.executionCount());

        assertEquals(
                1,
                snapshot.executionFailureCount()
        );

        assertEquals(0, snapshot.successCount());
        assertEquals(0, snapshot.failureCount());

        assertEquals(
                3000,
                snapshot.lastDurationMillis()
        );
    }

    @Test
    void recordSkippedItems() {

        metrics.recordExecution(
                IntegrationType.RECEIPT,
                8,
                2,
                5,
                1000
        );

        MetricsSnapshot snapshot =
                metrics.snapshot(
                        IntegrationType.RECEIPT
                );

        assertEquals(5, snapshot.skippedCount());
        assertEquals(10, snapshot.processedCount());

        assertEquals(
                80.0,
                snapshot.successRate(),
                0.001
        );
    }

    @Test
    void returnZeroRateWhenNoItemsProcessed() {

        MetricsSnapshot snapshot =
                metrics.snapshot(
                        IntegrationType.ORDER
                );

        assertEquals(
                0.0,
                snapshot.successRate(),
                0.001
        );

        assertFalse(
                snapshot.hasProcessedItems()
        );
    }

    @Test
    void rejectNegativeMetricValues() {

        assertThrows(
                IllegalArgumentException.class,
                () -> metrics.recordExecution(
                        IntegrationType.ORDER,
                        -1,
                        0,
                        0,
                        100
                )
        );

        assertEquals(
                0,
                metrics.snapshot(
                        IntegrationType.ORDER
                ).executionCount()
        );
    }

    @Test
    void rejectNegativeDuration() {

        assertThrows(
                IllegalArgumentException.class,
                () -> metrics.recordExecutionFailure(
                        IntegrationType.RECEIPT,
                        -100
                )
        );
    }

    @Test
    void recordLastExecutionTime() {

        metrics.recordExecution(
                IntegrationType.ORDER,
                1,
                0,
                0,
                100
        );

        MetricsSnapshot snapshot =
                metrics.snapshot(
                        IntegrationType.ORDER
                );

        assertEquals(
                fixedTime,
                snapshot.lastExecutedAt()
        );
    }

    @Test
    void createCompleteMetricsSnapshot() {

        metrics.recordExecution(
                IntegrationType.ORDER,
                63,
                7,
                0,
                100
        );

        IntegrationMetricsSnapshot snapshot =
                metrics.snapshotAll();

        assertEquals(
                fixedTime,
                snapshot.startedAt()
        );

        assertEquals(
                fixedTime,
                snapshot.collectedAt()
        );

        assertEquals(
                63,
                snapshot.order().successCount()
        );

        assertEquals(
                0,
                snapshot.receipt().successCount()
        );

        assertEquals(
                0,
                snapshot.shipment().successCount()
        );

        assertTrue(
                snapshot.uptimeSeconds() >= 0
        );
    }

    @Test
    void preservePreviousSnapshot() {

        metrics.recordExecution(
                IntegrationType.ORDER,
                10,
                0,
                0,
                100
        );

        MetricsSnapshot previous =
                metrics.snapshot(
                        IntegrationType.ORDER
                );

        metrics.recordExecution(
                IntegrationType.ORDER,
                20,
                0,
                0,
                200
        );

        assertEquals(
                10,
                previous.successCount()
        );

        assertEquals(
                30,
                metrics.snapshot(
                        IntegrationType.ORDER
                ).successCount()
        );
    }

    @Test
    void recordMetricsConcurrently()
            throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(10);

        try {

            List<Future<?>> futures =
                    new ArrayList<>();

            for (int i = 0; i < 1000; i++) {

                futures.add(
                        executor.submit(() -> {

                            metrics.recordExecution(
                                    IntegrationType.ORDER,
                                    1,
                                    0,
                                    0,
                                    10
                            );
                        })
                );
            }

            for (Future<?> future : futures) {

                future.get(
                        5,
                        TimeUnit.SECONDS
                );
            }

            MetricsSnapshot snapshot =
                    metrics.snapshot(
                            IntegrationType.ORDER
                    );

            assertEquals(
                    1000,
                    snapshot.executionCount()
            );

            assertEquals(
                    1000,
                    snapshot.successCount()
            );

            assertEquals(
                    10000,
                    snapshot.totalDurationMillis()
            );

        } finally {

            executor.shutdownNow();
        }
    }
    @Test
    void recordReceiptProcessingResult() {

        com.example.eai.model.ReceiptProcessingResult result =
                new com.example.eai.model.ReceiptProcessingResult(
                        10, 2, 1, 1, 6
                );

        metrics.recordExecution(
                IntegrationType.RECEIPT,
                result.successCount(),
                result.failureCount(),
                (long) result.skippedCount()
                        + result.notProcessedCount(),
                500
        );

        MetricsSnapshot snapshot =
                metrics.snapshot(
                        IntegrationType.RECEIPT
                );

        assertEquals(1, snapshot.executionCount());
        assertEquals(2, snapshot.successCount());
        assertEquals(1, snapshot.failureCount());
        assertEquals(7, snapshot.skippedCount());
        assertEquals(3, snapshot.processedCount());
        assertEquals(500, snapshot.lastDurationMillis());
    }
}