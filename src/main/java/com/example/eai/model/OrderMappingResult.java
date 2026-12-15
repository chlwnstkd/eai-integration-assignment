package com.example.eai.model;

import java.util.List;

public record OrderMappingResult(
        List<OrderData> orders,
        List<OrderMappingError> errors
) {

    public OrderMappingResult {

        orders = List.copyOf(orders);
        errors = List.copyOf(errors);
    }

    public int successCount() {
        return orders.size();
    }

    public int failureCount() {
        return errors.size();
    }

    public int totalCount() {
        return successCount() + failureCount();
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    @Override
    public String toString() {
        return "OrderMappingResult[successCount="
                + successCount()
                + ", failureCount="
                + failureCount()
                + "]";
    }
}