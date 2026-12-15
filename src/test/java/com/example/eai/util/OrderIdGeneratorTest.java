package com.example.eai.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrderIdGeneratorTest {

    private final OrderIdGenerator generator =
            new OrderIdGenerator();

    @Test
    void generateFirstOrderId() {

        assertEquals(
                "O001",
                generator.generate(1)
        );
    }

    @Test
    void generateNextOrderId() {

        assertEquals(
                "O064",
                generator.generate(64)
        );
    }

    @Test
    void generateLastOrderId() {

        assertEquals(
                "O999",
                generator.generate(999)
        );
    }

    @Test
    void extractOrderNumber() {

        assertEquals(
                63,
                generator.extractNumber("O063")
        );
    }

    @Test
    void rejectInvalidOrderId() {

        assertThrows(
                IllegalArgumentException.class,
                () -> generator.extractNumber("O01")
        );
    }

    @Test
    void rejectZeroNumber() {

        assertThrows(
                IllegalStateException.class,
                () -> generator.generate(0)
        );
    }

    @Test
    void rejectExceededNumber() {

        assertThrows(
                IllegalStateException.class,
                () -> generator.generate(1000)
        );
    }
}