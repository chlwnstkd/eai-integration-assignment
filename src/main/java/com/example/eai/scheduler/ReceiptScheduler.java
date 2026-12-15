package com.example.eai.scheduler;

import com.example.eai.service.ReceiptService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.Objects;

public class ReceiptScheduler implements AutoCloseable {

    private static final Logger log =
            LoggerFactory.getLogger(
                    ReceiptScheduler.class
            );

    private final ReceiptService receiptService;

    private final JobScheduler scheduler;

    private final int batchSize;

    public ReceiptScheduler(
            ReceiptService receiptService,
            long initialDelaySeconds,
            long delaySeconds,
            int batchSize
    ) {

        this.receiptService =
                Objects.requireNonNull(receiptService);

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

        try {

            receiptService.processPendingReceipts(
                    batchSize
            );

        } catch (SQLException e) {

            log.error(
                    "Receipt job database failure. SQLState: {}, ErrorCode: {}",
                    e.getSQLState(),
                    e.getErrorCode()
            );
        }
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