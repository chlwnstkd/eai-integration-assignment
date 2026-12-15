package com.example.eai.monitoring;

import com.example.eai.model.OrderStatus;
import com.example.eai.model.ReceiptTransferHistory;
import com.example.eai.model.Shipment;
import com.example.eai.repository.OrderRepository;
import com.example.eai.repository.ReceiptHistoryRepository;
import com.example.eai.repository.ShipmentRepository;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;

public class OrderDetailService {

    private final OrderRepository orderRepository;

    private final ShipmentRepository shipmentRepository;

    private final ReceiptHistoryRepository
            receiptHistoryRepository;

    private final IntegrationErrorHistory errorHistory;

    public OrderDetailService(
            OrderRepository orderRepository,
            ShipmentRepository shipmentRepository,
            ReceiptHistoryRepository receiptHistoryRepository,
            IntegrationErrorHistory errorHistory
    ) {

        this.orderRepository =
                Objects.requireNonNull(orderRepository);

        this.shipmentRepository =
                Objects.requireNonNull(shipmentRepository);

        this.receiptHistoryRepository =
                Objects.requireNonNull(receiptHistoryRepository);

        this.errorHistory =
                Objects.requireNonNull(errorHistory);
    }

    public Optional<OrderDetailResponse> findByOrderId(
            String orderId
    ) throws SQLException, IOException {

        if (orderId == null
                || !orderId.matches("[A-Z][0-9]{3}")) {

            throw new IllegalArgumentException(
                    "Invalid order ID."
            );
        }

        Optional<OrderStatus> statusResult =
                orderRepository.findStatusById(
                        orderId
                );

        if (statusResult.isEmpty()) {

            return Optional.empty();
        }

        OrderStatus status =
                statusResult.get();

        Optional<Shipment> shipment =
                shipmentRepository.findByOrderId(
                        orderId
                );

        Optional<ReceiptTransferHistory> receiptHistory =
                receiptHistoryRepository.findByOrderId(
                        orderId
                );

        boolean reviewRequired =
                receiptHistory
                        .map(history ->
                                history.status()
                                        .requiresReview()
                        )
                        .orElse(false);

        boolean shipmentRecordConsistent =
                status.isShipmentCompleted()
                        == shipment.isPresent();

        return Optional.of(
                new OrderDetailResponse(
                        orderId,
                        status,
                        true,
                        status.isReceiptCompleted(),
                        status.isShipmentCompleted(),
                        status.isCompleted(),
                        shipment.map(
                                Shipment::shipmentId
                        ).orElse(null),
                        receiptHistory.orElse(null),
                        reviewRequired,
                        shipmentRecordConsistent,
                        errorHistory.findByOrderId(
                                orderId
                        )
                )
        );
    }
}