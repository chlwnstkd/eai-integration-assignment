package com.example.eai.model;

public record OrderMappingError(
        int itemNumber,
        ItemInfo item,
        MappingErrorCode errorCode,
        String message
) {

    @Override
    public String toString() {
        return "OrderMappingError[itemNumber="
                + itemNumber
                + ", errorCode="
                + errorCode
                + "]";
    }
}