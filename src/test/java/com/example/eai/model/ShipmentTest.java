package com.example.eai.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ShipmentTest {

    @Test
    void createValidShipment() {

        Shipment shipment = new Shipment(
                "S001",
                "TEST_KEY",
                "O001",
                "I001",
                "테스트 주소"
        );

        assertEquals("S001", shipment.shipmentId());
        assertEquals("TEST_KEY", shipment.applicantKey());
        assertEquals("O001", shipment.orderId());
        assertEquals("I001", shipment.itemId());
        assertEquals("테스트 주소", shipment.address());
    }

    @Test
    void rejectInvalidShipmentId() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new Shipment(
                        "S01",
                        "TEST_KEY",
                        "O001",
                        "I001",
                        "테스트 주소"
                )
        );
    }

    @Test
    void rejectInvalidOrderId() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new Shipment(
                        "S001",
                        "TEST_KEY",
                        "INVALID",
                        "I001",
                        "테스트 주소"
                )
        );
    }

    @Test
    void rejectMissingApplicantKey() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new Shipment(
                        "S001",
                        null,
                        "O001",
                        "I001",
                        "테스트 주소"
                )
        );
    }

    @Test
    void rejectMissingItemId() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new Shipment(
                        "S001",
                        "TEST_KEY",
                        "O001",
                        "",
                        "테스트 주소"
                )
        );
    }

    @Test
    void rejectBlankAddress() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new Shipment(
                        "S001",
                        "TEST_KEY",
                        "O001",
                        "I001",
                        " "
                )
        );
    }

    @Test
    void redactSensitiveInformation() {

        Shipment shipment = new Shipment(
                "S001",
                "TEST_KEY",
                "O001",
                "I001",
                "테스트 주소"
        );

        assertEquals(
                "Shipment[REDACTED]",
                shipment.toString()
        );
    }
}