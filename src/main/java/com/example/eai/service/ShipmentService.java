package com.example.eai.service;

import com.example.eai.model.Order;
import com.example.eai.model.OrderStatus;
import com.example.eai.model.ShipmentProcessingResult;
import com.example.eai.model.ShipmentSaveResult;
import com.example.eai.repository.OrderRepository;
import com.example.eai.repository.ShipmentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class ShipmentService {

    private static final Logger log =
            LoggerFactory.getLogger(
                    ShipmentService.class
            );

    private final OrderRepository orderRepository;

    private final ShipmentRepository shipmentRepository;

    private final OrderStatusService orderStatusService;

    public ShipmentService(
            OrderRepository orderRepository,
            ShipmentRepository shipmentRepository
    ) {

        this.orderRepository =
                Objects.requireNonNull(orderRepository);

        this.shipmentRepository =
                Objects.requireNonNull(shipmentRepository);

        this.orderStatusService =
                new OrderStatusService(orderRepository);
    }

    public synchronized ShipmentProcessingResult
    processPendingShipments(int maxCount)
            throws SQLException {

        if (maxCount < 1) {

            throw new IllegalArgumentException(
                    "Positive shipment limit is required."
            );
        }

        List<Order> pendingOrders =
                findPendingOrders();

        List<Order> orders =
                pendingOrders.stream()
                        .limit(maxCount)
                        .toList();

        log.info(
                "Shipment processing started. Pending: {}, Target: {}",
                pendingOrders.size(),
                orders.size()
        );

        int successCount = 0;
        int failureCount = 0;
        int createdCount = 0;
        int reusedCount = 0;

        for (Order order : orders) {

            String stage = "SHIPMENT_SAVE";

            try {

                ShipmentSaveResult saveResult =
                        shipmentRepository.saveIfAbsent(
                                order
                        );

                if (saveResult.created()) {

                    createdCount++;

                } else {

                    reusedCount++;
                }

                log.info(
                        "Shipment data confirmed. OrderId: {}, ShipmentId: {}, Created: {}",
                        order.orderId(),
                        saveResult.shipment()
                                .shipmentId(),
                        saveResult.created()
                );

                stage = "STATUS_UPDATE";

                boolean updated =
                        orderStatusService.completeShipment(
                                order.orderId(),
                                order.status()
                        );

                if (!updated) {

                    failureCount++;

                    log.error(
                            "Shipment status update not confirmed. OrderId: {}",
                            order.orderId()
                    );

                    continue;
                }

                successCount++;

                log.info(
                        "Shipment processing successful. OrderId: {}",
                        order.orderId()
                );

            } catch (SQLException e) {

                failureCount++;

                log.error(
                        "Shipment database failure. OrderId: {}, Stage: {}, SQLState: {}, ErrorCode: {}",
                        order.orderId(),
                        stage,
                        e.getSQLState(),
                        e.getErrorCode()
                );

            } catch (RuntimeException e) {

                failureCount++;

                log.error(
                        "Shipment processing failed. OrderId: {}, Stage: {}, Type: {}",
                        order.orderId(),
                        stage,
                        e.getClass().getSimpleName()
                );
            }
        }

        ShipmentProcessingResult result =
                new ShipmentProcessingResult(
                        orders.size(),
                        successCount,
                        failureCount,
                        createdCount,
                        reusedCount
                );

        log.info(
                "Shipment processing completed. Target: {}, Success: {}, Failure: {}, Created: {}, Reused: {}",
                result.targetCount(),
                result.successCount(),
                result.failureCount(),
                result.createdCount(),
                result.reusedCount()
        );

        return result;
    }

    private List<Order> findPendingOrders()
            throws SQLException {

        Map<String, Order> orders =
                new LinkedHashMap<>();

        for (Order order :
                orderRepository.findByStatus(
                        OrderStatus.RECEIVED
                )) {

            orders.put(order.orderId(), order);
        }

        for (Order order :
                orderRepository.findByStatus(
                        OrderStatus.RECEIPT_UPLOADED
                )) {

            orders.put(order.orderId(), order);
        }

        return orders.values()
                .stream()
                .sorted(
                        Comparator.comparing(
                                Order::orderId
                        )
                )
                .toList();
    }
}