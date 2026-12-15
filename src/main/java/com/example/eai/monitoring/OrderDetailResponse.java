package com.example.eai.monitoring;

import com.example.eai.model.OrderStatus;
import com.example.eai.model.ReceiptTransferHistory;

import java.util.List;

public record OrderDetailResponse(
        String orderId,
        OrderStatus orderStatus,
        boolean orderSaved,
        boolean receiptCompleted,
        boolean shipmentCompleted,
        boolean integrationCompleted,
        String shipmentId,
        ReceiptTransferHistory receiptHistory,
        boolean receiptReviewRequired,
        boolean shipmentRecordConsistent,
        List<IntegrationError> recentErrors
) {

    public OrderDetailResponse {

        recentErrors =
                List.copyOf(recentErrors);
    }
}