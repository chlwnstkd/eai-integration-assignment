package com.example.eai.service;

import com.example.eai.model.Order;
import com.example.eai.model.OrderStatus;
import com.example.eai.receipt.ReceiptFileGenerator;
import com.example.eai.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;

public class ReceiptService {

    private static final Logger log =
            LoggerFactory.getLogger(
                    ReceiptService.class
            );

    private final OrderRepository orderRepository;

    private final ReceiptFileGenerator fileGenerator;

    public ReceiptService(
            OrderRepository orderRepository,
            ReceiptFileGenerator fileGenerator
    ) {

        this.orderRepository =
                Objects.requireNonNull(orderRepository);

        this.fileGenerator =
                Objects.requireNonNull(fileGenerator);
    }

    public void generatePendingReceipts()
            throws SQLException {

        List<Order> orders =
                orderRepository.findByStatus(
                        OrderStatus.RECEIVED
                );

        log.info(
                "Receipt generation started. Count: {}",
                orders.size()
        );

        int successCount = 0;
        int failureCount = 0;

        for (Order order : orders) {

            try {

                fileGenerator.generate(order);

                successCount++;

                log.info(
                        "Receipt file ready. OrderId: {}",
                        order.orderId()
                );

            } catch (IOException |
                     IllegalArgumentException e) {

                failureCount++;

                log.error(
                        "Receipt generation failed. OrderId: {}, Type: {}",
                        order.orderId(),
                        e.getClass().getSimpleName()
                );
            }
        }

        log.info(
                "Receipt generation completed. Total: {}, Success: {}, Failure: {}",
                orders.size(),
                successCount,
                failureCount
        );
    }
}