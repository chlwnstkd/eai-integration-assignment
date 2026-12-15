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
import java.util.List;
import java.util.Objects;

public class ShipmentService {

    private static final Logger log =
            LoggerFactory.getLogger(
                    ShipmentService.class
            );

    private final OrderRepository orderRepository;

    private final ShipmentRepository shipmentRepository;

    public ShipmentService(
            OrderRepository orderRepository,
            ShipmentRepository shipmentRepository
    ) {

        this.orderRepository =
                Objects.requireNonNull(orderRepository);

        this.shipmentRepository =
                Objects.requireNonNull(shipmentRepository);
    }

    public synchronized ShipmentProcessingResult
    processPendingShipments(int maxCount)
            throws SQLException {

        // 1. 처리 개수 검증
        if (maxCount < 1) {

            throw new IllegalArgumentException(
                    "Positive shipment limit is required."
            );
        }

        // 2. 배송 대상 주문 조회
        List<Order> pendingOrders =
                orderRepository.findByStatus(
                        OrderStatus.RECEIPT_UPLOADED
                );

        // 3. 이번 실행에서 처리할 주문 제한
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

        // 4. 주문별 배송 처리
        for (Order order : orders) {

            String stage = "SHIPMENT_SAVE";

            try {

                // 5. 배송 데이터 저장 또는 기존 데이터 조회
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
                        saveResult.shipment().shipmentId(),
                        saveResult.created()
                );

                // 6. 주문 상태 변경
                stage = "STATUS_UPDATE";

                boolean updated =
                        orderRepository.updateStatus(
                                order.orderId(),
                                OrderStatus.RECEIPT_UPLOADED,
                                OrderStatus.SHIPPED
                        );

                // 7. 상태 변경 결과 확인
                if (!updated) {

                    failureCount++;

                    log.error(
                            "Shipment saved but order status update not confirmed. OrderId: {}",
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
                        "Shipment processing failed. OrderId: {}, Stage: {}, SQLState: {}, ErrorCode: {}",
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

        // 8. 처리 결과 생성
        ShipmentProcessingResult result =
                new ShipmentProcessingResult(
                        orders.size(),
                        successCount,
                        failureCount,
                        createdCount,
                        reusedCount
                );

        // 9. 전체 처리 결과 기록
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
}