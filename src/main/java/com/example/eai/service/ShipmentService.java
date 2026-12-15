package com.example.eai.service;

import com.example.eai.model.Order;
import com.example.eai.model.OrderStatus;
import com.example.eai.model.ShipmentProcessingResult;
import com.example.eai.model.ShipmentSaveResult;
import com.example.eai.repository.OrderRepository;
import com.example.eai.repository.ShipmentRepository;
import com.example.eai.monitoring.IntegrationErrorHistory;
import com.example.eai.monitoring.IntegrationType;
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

    private final IntegrationErrorHistory errorHistory;

    public ShipmentService(
            OrderRepository orderRepository,
            ShipmentRepository shipmentRepository
    ) {

        this(
                orderRepository,
                shipmentRepository,
                new IntegrationErrorHistory()
        );
    }

    public ShipmentService(
            OrderRepository orderRepository,
            ShipmentRepository shipmentRepository,
            IntegrationErrorHistory errorHistory
    ) {

        this.orderRepository =
                Objects.requireNonNull(orderRepository);

        this.shipmentRepository =
                Objects.requireNonNull(shipmentRepository);

        this.errorHistory =
                Objects.requireNonNull(errorHistory);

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

        // 1. 배송 처리 대상 주문 조회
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

        // 2. 주문별 배송 업무 처리
        for (Order order : orders) {

            String stage = "SHIPMENT_SAVE";

            try {

                // 3. 배송 데이터 저장 및 중복 확인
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

                // 4. 주문 DB 배송 완료 상태 반영
                stage = "STATUS_UPDATE";

                boolean updated =
                        orderStatusService.completeShipment(
                                order.orderId(),
                                order.status()
                        );

                if (!updated) {

                    failureCount++;

                    recordError(
                            order.orderId(),
                            stage,
                            "STATUS_UPDATE_NOT_CONFIRMED"
                    );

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

                recordError(
                        order.orderId(),
                        stage,
                        "DATABASE_ERROR"
                );

                log.error(
                        "Shipment database failure. OrderId: {}, Stage: {}, SQLState: {}, ErrorCode: {}",
                        order.orderId(),
                        stage,
                        e.getSQLState(),
                        e.getErrorCode()
                );

            } catch (RuntimeException e) {

                failureCount++;

                recordError(
                        order.orderId(),
                        stage,
                        "PROCESSING_ERROR"
                );

                log.error(
                        "Shipment processing failed. OrderId: {}, Stage: {}, Type: {}",
                        order.orderId(),
                        stage,
                        e.getClass().getSimpleName()
                );
            }
        }

        // 5. 배송 처리 결과 집계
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

    // 배송 처리 대상 주문 조회
    private List<Order> findPendingOrders()
            throws SQLException {

        Map<String, Order> orders =
                new LinkedHashMap<>();

        for (Order order :
                orderRepository.findByStatus(
                        OrderStatus.RECEIVED
                )) {

            orders.put(
                    order.orderId(),
                    order
            );
        }

        for (Order order :
                orderRepository.findByStatus(
                        OrderStatus.RECEIPT_UPLOADED
                )) {

            orders.put(
                    order.orderId(),
                    order
            );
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

    // 모니터링을 위한 개별 주문 오류 기록
    private void recordError(
            String orderId,
            String stage,
            String errorCode
    ) {

        errorHistory.record(
                orderId,
                IntegrationType.SHIPMENT,
                stage,
                errorCode
        );
    }
}