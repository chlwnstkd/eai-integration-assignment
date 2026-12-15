package com.example.eai.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrderStatusTest {

    @Test
    void receiptFirst() {

        OrderStatus status =
                OrderStatus.RECEIVED
                        .afterReceiptCompleted();

        assertEquals(
                OrderStatus.RECEIPT_UPLOADED,
                status
        );

        assertTrue(status.isReceiptCompleted());

        assertFalse(status.isShipmentCompleted());

        assertEquals(
                OrderStatus.SHIPPED,
                status.afterShipmentCompleted()
        );
    }

    @Test
    void shipmentFirst() {

        OrderStatus status =
                OrderStatus.RECEIVED
                        .afterShipmentCompleted();

        assertEquals(
                OrderStatus.SHIPMENT_SAVED,
                status
        );

        assertFalse(status.isReceiptCompleted());

        assertTrue(status.isShipmentCompleted());

        assertEquals(
                OrderStatus.SHIPPED,
                status.afterReceiptCompleted()
        );
    }

    @Test
    void preserveCompletedStatus() {

        assertEquals(
                OrderStatus.SHIPPED,
                OrderStatus.SHIPPED
                        .afterReceiptCompleted()
        );

        assertEquals(
                OrderStatus.SHIPPED,
                OrderStatus.SHIPPED
                        .afterShipmentCompleted()
        );

        assertTrue(
                OrderStatus.SHIPPED.isCompleted()
        );
    }

    @Test
    void allowValidTransitions() {

        assertTrue(
                OrderStatus.RECEIVED.canTransitionTo(
                        OrderStatus.RECEIPT_UPLOADED
                )
        );

        assertTrue(
                OrderStatus.RECEIVED.canTransitionTo(
                        OrderStatus.SHIPMENT_SAVED
                )
        );

        assertTrue(
                OrderStatus.RECEIPT_UPLOADED
                        .canTransitionTo(
                                OrderStatus.SHIPPED
                        )
        );

        assertTrue(
                OrderStatus.SHIPMENT_SAVED
                        .canTransitionTo(
                                OrderStatus.SHIPPED
                        )
        );
    }

    @Test
    void rejectBackwardTransitions() {

        assertFalse(
                OrderStatus.SHIPPED.canTransitionTo(
                        OrderStatus.RECEIVED
                )
        );

        assertFalse(
                OrderStatus.RECEIPT_UPLOADED
                        .canTransitionTo(
                                OrderStatus.RECEIVED
                        )
        );

        assertFalse(
                OrderStatus.SHIPMENT_SAVED
                        .canTransitionTo(
                                OrderStatus.RECEIVED
                        )
        );
    }

    @Test
    void rejectInvalidDirectTransition() {

        assertFalse(
                OrderStatus.RECEIVED.canTransitionTo(
                        OrderStatus.SHIPPED
                )
        );
    }

    @Test
    void rejectSwitchingBetweenPartialStatuses() {

        assertFalse(
                OrderStatus.SHIPMENT_SAVED
                        .canTransitionTo(
                                OrderStatus.RECEIPT_UPLOADED
                        )
        );

        assertFalse(
                OrderStatus.RECEIPT_UPLOADED
                        .canTransitionTo(
                                OrderStatus.SHIPMENT_SAVED
                        )
        );
    }

    @Test
    void rejectNullAndSameStatus() {

        assertFalse(
                OrderStatus.RECEIVED
                        .canTransitionTo(null)
        );

        assertFalse(
                OrderStatus.RECEIVED.canTransitionTo(
                        OrderStatus.RECEIVED
                )
        );
    }
}