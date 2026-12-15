package com.example.eai.scheduler;

import com.example.eai.model.ReceiptProcessingResult;
import com.example.eai.monitoring.IntegrationMetrics;
import com.example.eai.monitoring.IntegrationType;
import com.example.eai.service.ReceiptService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

public class ReceiptScheduler implements AutoCloseable {

    private static final Logger log =
            LoggerFactory.getLogger(
                    ReceiptScheduler.class
            );

    private final ReceiptService receiptService;

    private final IntegrationMetrics metrics;

    private final JobScheduler scheduler;

    private final int batchSize;

    public ReceiptScheduler(
            ReceiptService receiptService,
            long initialDelaySeconds,
            long delaySeconds,
            int batchSize,
            IntegrationMetrics metrics
    ) {

        this.receiptService =
                Objects.requireNonNull(receiptService);

        this.metrics =
                Objects.requireNonNull(metrics);

        if (batchSize < 1) {

            throw new IllegalArgumentException(
                    "Positive receipt batch size is required."
            );
        }

        this.batchSize = batchSize;

        this.scheduler =
                new JobScheduler(
                        "receipt",
                        this::processReceipts,
                        initialDelaySeconds,
                        delaySeconds
                );
    }

    private void processReceipts() {

        long startTime = System.nanoTime();

        try {

            ReceiptProcessingResult result =
                    receiptService.processPendingReceipts(
                            batchSize
                    );

            metrics.recordExecution(
                    IntegrationType.RECEIPT,
                    result.successCount(),
                    result.failureCount(),
                    (long) result.skippedCount()
                            + result.notProcessedCount(),
                    elapsedMillis(startTime)
            );

            if (result.hasFailures()) {

                log.warn(
                        "Receipt job completed with failures. Success: {}, Failure: {}",
                        result.successCount(),
                        result.failureCount()
                );
            }

        } catch (SQLException e) {

            metrics.recordExecutionFailure(
                    IntegrationType.RECEIPT,
                    elapsedMillis(startTime)
            );

            log.error(
                    "Receipt job database failure. SQLState: {}, ErrorCode: {}",
                    e.getSQLState(),
                    e.getErrorCode()
            );

        } catch (RuntimeException e) {

            metrics.recordExecutionFailure(
                    IntegrationType.RECEIPT,
                    elapsedMillis(startTime)
            );

            throw e;
        }
    }

    private long elapsedMillis(long startTime) {

        return TimeUnit.NANOSECONDS.toMillis(
                System.nanoTime() - startTime
        );
    }

    public void start() {

        scheduler.start();
    }

    public boolean isRunning() {

        return scheduler.isRunning();
    }

    @Override
    public void close() {

        scheduler.close();
    }
}