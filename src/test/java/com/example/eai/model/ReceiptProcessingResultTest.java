package com.example.eai.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReceiptProcessingResultTest {

    @Test
    void createSuccessfulResult() {

        ReceiptProcessingResult result =
                new ReceiptProcessingResult(
                        10, 10, 0, 0, 0
                );

        assertEquals(10, result.targetCount());
        assertEquals(10, result.successCount());
        assertFalse(result.hasFailures());
    }

    @Test
    void createPartialFailureResult() {

        ReceiptProcessingResult result =
                new ReceiptProcessingResult(
                        10, 2, 1, 0, 7
                );

        assertEquals(2, result.successCount());
        assertEquals(1, result.failureCount());
        assertEquals(7, result.notProcessedCount());

        assertTrue(result.hasFailures());
    }

    @Test
    void createSkippedResult() {

        ReceiptProcessingResult result =
                new ReceiptProcessingResult(
                        5, 2, 0, 3, 0
                );

        assertEquals(3, result.skippedCount());

        assertFalse(result.hasFailures());
    }

    @Test
    void createEmptyResult() {

        ReceiptProcessingResult result =
                new ReceiptProcessingResult(
                        0, 0, 0, 0, 0
                );

        assertEquals(0, result.targetCount());

        assertFalse(result.hasFailures());
    }

    @Test
    void rejectNegativeCount() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ReceiptProcessingResult(
                        10, -1, 1, 0, 10
                )
        );
    }

    @Test
    void rejectMismatchedCounts() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ReceiptProcessingResult(
                        10, 5, 1, 0, 0
                )
        );
    }
}