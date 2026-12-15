package com.example.eai.service;

import com.example.eai.model.OrderStatus;
import com.example.eai.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.Objects;

public class OrderStatusService {

    private static final Logger log =
            LoggerFactory.getLogger(
                    OrderStatusService.class
            );

    private static final int MAX_ATTEMPTS = 3;

    private final OrderRepository orderRepository;

    public OrderStatusService(
            OrderRepository orderRepository
    ) {

        this.orderRepository =
                Objects.requireNonNull(orderRepository);
    }

    public boolean completeReceipt(
            String orderId,
            OrderStatus initialStatus
    ) throws SQLException {

        return complete(
                orderId,
                initialStatus,
                true
        );
    }

    public boolean completeShipment(
            String orderId,
            OrderStatus initialStatus
    ) throws SQLException {

        return complete(
                orderId,
                initialStatus,
                false
        );
    }

    private boolean complete(
            String orderId,
            OrderStatus initialStatus,
            boolean receipt
    ) throws SQLException {

        if (orderId == null
                || !orderId.matches("[A-Z][0-9]{3}")) {

            throw new IllegalArgumentException(
                    "Invalid order ID."
            );
        }

        OrderStatus currentStatus =
                Objects.requireNonNull(initialStatus);

        for (int attempt = 1;
             attempt <= MAX_ATTEMPTS;
             attempt++) {

            boolean alreadyCompleted =
                    receipt
                            ? currentStatus.isReceiptCompleted()
                            : currentStatus.isShipmentCompleted();

            if (alreadyCompleted) {

                log.info(
                        "Order integration status already completed. OrderId: {}, Status: {}",
                        orderId,
                        currentStatus
                );

                return true;
            }

            OrderStatus nextStatus =
                    receipt
                            ? currentStatus.afterReceiptCompleted()
                            : currentStatus.afterShipmentCompleted();

            boolean updated =
                    orderRepository.updateStatus(
                            orderId,
                            currentStatus,
                            nextStatus
                    );

            if (updated) {

                return true;
            }

            log.warn(
                    "Order status conflict. OrderId: {}, Attempt: {}",
                    orderId,
                    attempt
            );

            currentStatus =
                    orderRepository.findStatusById(orderId)
                            .orElseThrow(() ->
                                    new IllegalStateException(
                                            "Order no longer exists."
                                    )
                            );
        }

        return receipt
                ? currentStatus.isReceiptCompleted()
                : currentStatus.isShipmentCompleted();
    }
}