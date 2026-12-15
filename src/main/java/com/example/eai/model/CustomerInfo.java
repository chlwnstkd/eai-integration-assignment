package com.example.eai.model;

public record CustomerInfo(
        String userId,
        String name,
        String address
) {

    @Override
    public String toString() {
        return "CustomerInfo[REDACTED]";
    }
}