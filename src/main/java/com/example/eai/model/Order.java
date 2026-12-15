package com.example.eai.model;

public record Order(
        String orderId,
        String applicantKey,
        String userId,
        String itemId,
        String name,
        String address,
        String itemName,
        String price,
        OrderStatus status
) {

    public static Order from(
            String orderId,
            String applicantKey,
            OrderData data
    ) {

        return new Order(
                orderId,
                applicantKey,
                data.userId(),
                data.itemId(),
                data.name(),
                data.address(),
                data.itemName(),
                data.price(),
                OrderStatus.RECEIVED
        );
    }

    @Override
    public String toString() {
        return "Order[REDACTED]";
    }
}