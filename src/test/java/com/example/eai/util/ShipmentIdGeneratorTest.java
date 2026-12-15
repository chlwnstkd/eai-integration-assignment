package com.example.eai.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ShipmentIdGeneratorTest {

    private final ShipmentIdGenerator generator =
            new ShipmentIdGenerator();

    @Test
    void generateFirstShipmentId() {

        assertEquals(
                "S001",
                generator.generate(1)
        );
    }

    @Test
    void generateMiddleShipmentId() {

        assertEquals(
                "S063",
                generator.generate(63)
        );
    }

    @Test
    void generateLastShipmentId() {

        assertEquals(
                "S999",
                generator.generate(999)
        );
    }

    @Test
    void extractShipmentNumber() {

        assertEquals(
                63,
                generator.extractNumber("S063")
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

    @Test
    void rejectInvalidShipmentId() {

        assertThrows(
                IllegalArgumentException.class,
                () -> generator.extractNumber("O001")
        );
    }

    @Test
    void rejectZeroShipmentId() {

        assertThrows(
                IllegalArgumentException.class,
                () -> generator.extractNumber("S000")
        );
    }
}