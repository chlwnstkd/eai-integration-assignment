package com.example.eai.model;

public enum OrderStatus {

    RECEIVED(false, false),

    RECEIPT_UPLOADED(true, false),

    SHIPMENT_SAVED(false, true),

    SHIPPED(true, true);

    private final boolean receiptCompleted;

    private final boolean shipmentCompleted;

    OrderStatus(
            boolean receiptCompleted,
            boolean shipmentCompleted
    ) {

        this.receiptCompleted = receiptCompleted;

        this.shipmentCompleted = shipmentCompleted;
    }

    public boolean isReceiptCompleted() {

        return receiptCompleted;
    }

    public boolean isShipmentCompleted() {

        return shipmentCompleted;
    }

    public boolean isCompleted() {

        return receiptCompleted
                && shipmentCompleted;
    }

    public OrderStatus afterReceiptCompleted() {

        return shipmentCompleted
                ? SHIPPED
                : RECEIPT_UPLOADED;
    }

    public OrderStatus afterShipmentCompleted() {

        return receiptCompleted
                ? SHIPPED
                : SHIPMENT_SAVED;
    }

    public boolean canTransitionTo(
            OrderStatus nextStatus
    ) {

        if (nextStatus == null
                || nextStatus == this) {

            return false;
        }

        return (!receiptCompleted
                && nextStatus == afterReceiptCompleted())

                || (!shipmentCompleted
                && nextStatus == afterShipmentCompleted());
    }
}