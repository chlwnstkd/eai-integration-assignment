package com.example.eai.model;

public record Shipment(
        String shipmentId,
        String applicantKey,
        String orderId,
        String itemId,
        String address
) {

    public Shipment {

        if (shipmentId == null
                || !shipmentId.matches("S[0-9]{3}")
                || shipmentId.equals("S000")) {

            throw new IllegalArgumentException(
                    "Invalid SHIPMENT_ID."
            );
        }

        if (orderId == null
                || !orderId.matches("[A-Z][0-9]{3}")) {

            throw new IllegalArgumentException(
                    "Invalid ORDER_ID."
            );
        }

        validateRequired(applicantKey, "APPLICANT_KEY");
        validateRequired(itemId, "ITEM_ID");
        validateRequired(address, "ADDRESS");
    }

    private static void validateRequired(
            String value,
            String fieldName
    ) {

        if (value == null || value.isBlank()) {

            throw new IllegalArgumentException(
                    fieldName + " is required."
            );
        }
    }

    @Override
    public String toString() {
        return "Shipment[REDACTED]";
    }
}