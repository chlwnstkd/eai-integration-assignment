package com.example.eai.scheduler;

import com.example.eai.model.ShipmentProcessingResult;
import com.example.eai.monitoring.IntegrationMetrics;
import com.example.eai.monitoring.IntegrationType;
import com.example.eai.service.ShipmentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

public class ShipmentScheduler implements AutoCloseable {

    private static final Logger log =
            LoggerFactory.getLogger(
                    ShipmentScheduler.class
            );

    private final ShipmentService shipmentService;

    private final IntegrationMetrics metrics;

    private final JobScheduler scheduler;

    private final int batchSize;

    public ShipmentScheduler(
            ShipmentService shipmentService,
            long initialDelaySeconds,
            long delaySeconds,
            int batchSize,
            IntegrationMetrics metrics
    ) {

        this.shipmentService =
                Objects.requireNonNull(shipmentService);

        this.metrics =
                Objects.requireNonNull(metrics);

        if (batchSize < 1) {

            throw new IllegalArgumentException(
                    "Positive shipment batch size is required."
            );
        }

        this.batchSize = batchSize;

        this.scheduler =
                new JobScheduler(
                        "shipment",
                        this::processShipments,
                        initialDelaySeconds,
                        delaySeconds
                );
    }

    private void processShipments() {

        long startTime = System.nanoTime();

        try {

            ShipmentProcessingResult result =
                    shipmentService.processPendingShipments(
                            batchSize
                    );

            metrics.recordExecution(
                    IntegrationType.SHIPMENT,
                    result.successCount(),
                    result.failureCount(),
                    0,
                    elapsedMillis(startTime)
            );

            if (result.hasFailures()) {

                log.warn(
                        "Shipment job completed with failures. Success: {}, Failure: {}",
                        result.successCount(),
                        result.failureCount()
                );

            } else {

                log.info(
                        "Shipment job completed. Success: {}",
                        result.successCount()
                );
            }

        } catch (SQLException e) {

            metrics.recordExecutionFailure(
                    IntegrationType.SHIPMENT,
                    elapsedMillis(startTime)
            );

            log.error(
                    "Shipment job database failure. SQLState: {}, ErrorCode: {}",
                    e.getSQLState(),
                    e.getErrorCode()
            );

        } catch (RuntimeException e) {

            metrics.recordExecutionFailure(
                    IntegrationType.SHIPMENT,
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