package com.example.eai.model;

public record ItemInfo(
        String userId,
        String itemId,
        String itemName,
        String price
) {

    @Override
    public String toString() {
        return "ItemInfo[REDACTED]";
    }
}