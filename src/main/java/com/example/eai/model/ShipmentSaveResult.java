package com.example.eai.model;

import java.util.Objects;

public record ShipmentSaveResult(
        Shipment shipment,
        boolean created
) {

    public ShipmentSaveResult {

        Objects.requireNonNull(shipment);
    }

    @Override
    public String toString() {

        return "ShipmentSaveResult[created="
                + created + "]";
    }
}