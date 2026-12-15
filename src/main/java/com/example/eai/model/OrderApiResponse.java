package com.example.eai.model;

import java.util.List;

public record OrderApiResponse(
        String status,
        int totalCount,
        int successCount,
        int failureCount,
        int savedCount,
        List<String> orderIds,
        List<ErrorDetail> errors
) {

    public record ErrorDetail(
            int itemNumber,
            String errorCode,
            String message
    ) {
    }

    public static OrderApiResponse from(
            OrderMappingResult result
    ) {

        return from(result, List.of());
    }

    public static OrderApiResponse from(
            OrderMappingResult result,
            List<Order> savedOrders
    ) {

        String status;

        if (result.successCount() == 0) {

            status = "FAILED";

        } else if (result.hasErrors()) {

            status = "PARTIAL_SUCCESS";

        } else {

            status = "SUCCESS";
        }

        List<ErrorDetail> errorDetails =
                result.errors()
                        .stream()
                        .map(error -> new ErrorDetail(
                                error.itemNumber(),
                                error.errorCode().name(),
                                error.message()
                        ))
                        .toList();

        List<String> orderIds =
                savedOrders.stream()
                        .map(Order::orderId)
                        .toList();

        return new OrderApiResponse(
                status,
                result.totalCount(),
                result.successCount(),
                result.failureCount(),
                savedOrders.size(),
                orderIds,
                errorDetails
        );
    }
}