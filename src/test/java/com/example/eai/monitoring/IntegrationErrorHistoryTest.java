package com.example.eai.monitoring;

import org.junit.jupiter.api.Test;

import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class IntegrationErrorHistoryTest {

    @Test
    void returnEmptyHistory() {

        IntegrationErrorHistory history =
                new IntegrationErrorHistory();

        assertEquals(0, history.size());

        assertTrue(history.findAll().isEmpty());
    }

    @Test
    void recordIntegrationError() {

        IntegrationErrorHistory history =
                new IntegrationErrorHistory();

        history.record(
                "O001",
                IntegrationType.RECEIPT,
                "FTP_UPLOAD",
                "IO_ERROR"
        );

        assertEquals(1, history.size());

        IntegrationError error =
                history.findAll().get(0);

        assertEquals("O001", error.orderId());

        assertEquals(
                "FTP_UPLOAD",
                error.stage()
        );

        assertEquals(
                "IO_ERROR",
                error.errorCode()
        );
    }

    @Test
    void removeOldestErrorWhenCapacityExceeded() {

        IntegrationErrorHistory history =
                new IntegrationErrorHistory(2);

        recordError(history, "O001");

        recordError(history, "O002");

        recordError(history, "O003");

        assertEquals(2, history.size());

        assertEquals(
                "O002",
                history.findAll().get(0).orderId()
        );

        assertEquals(
                "O003",
                history.findAll().get(1).orderId()
        );
    }

    @Test
    void filterErrorsByOrderId() {

        IntegrationErrorHistory history =
                new IntegrationErrorHistory();

        recordError(history, "O001");

        recordError(history, "O002");

        recordError(history, "O001");

        assertEquals(
                2,
                history.findByOrderId("O001").size()
        );

        assertEquals(
                1,
                history.findByOrderId("O002").size()
        );
    }

    @Test
    void rejectInvalidCapacity() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new IntegrationErrorHistory(0)
        );
    }

    @Test
    void preserveImmutableSnapshot() {

        IntegrationErrorHistory history =
                new IntegrationErrorHistory();

        recordError(history, "O001");

        var snapshot = history.findAll();

        recordError(history, "O002");

        assertEquals(1, snapshot.size());

        assertEquals(2, history.size());

        assertThrows(
                UnsupportedOperationException.class,
                snapshot::clear
        );
    }

    @Test
    void supportConcurrentRecording()
            throws Exception {

        IntegrationErrorHistory history =
                new IntegrationErrorHistory(200);

        var executor =
                Executors.newFixedThreadPool(4);

        try {

            var tasks =
                    new java.util.ArrayList<
                            java.util.concurrent.Future<?>
                            >();

            for (int i = 0; i < 1000; i++) {

                tasks.add(
                        executor.submit(() ->
                                recordError(
                                        history,
                                        "O001"
                                )
                        )
                );
            }

            for (var task : tasks) {

                task.get(
                        5,
                        TimeUnit.SECONDS
                );
            }

            assertEquals(
                    200,
                    history.size()
            );

        } finally {

            executor.shutdownNow();
        }
    }

    private void recordError(
            IntegrationErrorHistory history,
            String orderId
    ) {

        history.record(
                orderId,
                IntegrationType.RECEIPT,
                "FTP_UPLOAD",
                "IO_ERROR"
        );
    }
}