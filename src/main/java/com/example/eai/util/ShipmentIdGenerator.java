package com.example.eai.util;

import java.util.Locale;

public class ShipmentIdGenerator {

    private static final int MAX_NUMBER = 999;

    public String generate(int number) {

        if (number < 1 || number > MAX_NUMBER) {

            throw new IllegalStateException(
                    "SHIPMENT_ID number range exceeded."
            );
        }

        return String.format(
                Locale.ROOT,
                "S%03d",
                number
        );
    }

    public int extractNumber(String shipmentId) {

        if (shipmentId == null
                || !shipmentId.matches("S[0-9]{3}")
                || shipmentId.equals("S000")) {

            throw new IllegalArgumentException(
                    "Invalid SHIPMENT_ID format."
            );
        }

        return Integer.parseInt(
                shipmentId.substring(1)
        );
    }
}