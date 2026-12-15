package com.example.eai.model;

import java.util.List;

public record OrderApiResponse(
        String status,
        int totalCount,
        int successCount,
        int failureCount,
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

        return new OrderApiResponse(
                status,
                result.totalCount(),
                result.successCount(),
                result.failureCount(),
                errorDetails
        );
    }
}