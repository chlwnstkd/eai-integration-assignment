package com.example.eai.model;

public enum ReceiptTransferStatus {

    IN_PROGRESS,

    CONFIRMED,

    UNCERTAIN,

    COMPLETED;

    public boolean requiresReview() {

        return this == IN_PROGRESS
                || this == UNCERTAIN;
    }

    public boolean isTransferConfirmed() {

        return this == CONFIRMED
                || this == COMPLETED;
    }
}