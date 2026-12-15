package com.example.eai.model;

public record OrderData(
        String userId,
        String itemId,
        String name,
        String address,
        String itemName,
        String price
) {

    @Override
    public String toString() {
        return "OrderData[REDACTED]";
    }
}