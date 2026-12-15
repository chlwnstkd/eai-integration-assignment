package com.example.eai.service;

import com.example.eai.database.OracleConnectionFactory;
import com.example.eai.mapper.ShipmentMapper;
import com.example.eai.model.DatabaseConnectionInfo;
import com.example.eai.model.Order;
import com.example.eai.model.OrderStatus;
import com.example.eai.model.Shipment;
import com.example.eai.model.ShipmentProcessingResult;
import com.example.eai.model.ShipmentSaveResult;
import com.example.eai.repository.OrderRepository;
import com.example.eai.repository.ShipmentRepository;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ShipmentServiceTest {

    private final FakeOrderRepository orderRepository =
            new FakeOrderRepository();

    private final FakeShipmentRepository shipmentRepository =
            new FakeShipmentRepository();

    private final ShipmentService service =
            new ShipmentService(
                    orderRepository,
                    shipmentRepository
            );

    @Test
    void processNewShipmentSuccessfully()
            throws SQLException {

        orderRepository.orders.add(
                createOrder("O001")
        );

        ShipmentProcessingResult result =
                service.processPendingShipments(10);

        assertEquals(1, result.targetCount());
        assertEquals(1, result.successCount());
        assertEquals(0, result.failureCount());
        assertEquals(1, result.createdCount());
        assertEquals(0, result.reusedCount());

        assertEquals(
                OrderStatus.SHIPPED,
                orderRepository.orders.get(0).status()
        );

        assertEquals(
                1,
                shipmentRepository.savedShipments.size()
        );

        assertFalse(result.hasFailures());
    }

    @Test
    void returnEmptyResultWhenNoPendingOrders()
            throws SQLException {

        ShipmentProcessingResult result =
                service.processPendingShipments(10);

        assertEquals(0, result.targetCount());
        assertEquals(0, result.successCount());
        assertEquals(0, result.failureCount());
        assertEquals(0, result.createdCount());
        assertEquals(0, result.reusedCount());

        assertEquals(
                0,
                shipmentRepository.saveCalls
        );
    }

    @Test
    void respectProcessingLimit()
            throws SQLException {

        orderRepository.orders.add(
                createOrder("O001")
        );

        orderRepository.orders.add(
                createOrder("O002")
        );

        ShipmentProcessingResult result =
                service.processPendingShipments(1);

        assertEquals(1, result.targetCount());
        assertEquals(1, result.successCount());

        assertEquals(
                1,
                shipmentRepository.savedShipments.size()
        );

        assertEquals(
                OrderStatus.RECEIPT_UPLOADED,
                orderRepository.orders.get(1).status()
        );
    }

    @Test
    void keepOrderStatusWhenShipmentSaveFails()
            throws SQLException {

        orderRepository.orders.add(
                createOrder("O001")
        );

        shipmentRepository.failOrderId = "O001";

        ShipmentProcessingResult result =
                service.processPendingShipments(10);

        assertEquals(0, result.successCount());
        assertEquals(1, result.failureCount());
        assertEquals(0, result.createdCount());

        assertEquals(
                0,
                orderRepository.updateCalls
        );

        assertEquals(
                OrderStatus.RECEIPT_UPLOADED,
                orderRepository.orders.get(0).status()
        );

        assertTrue(result.hasFailures());
    }

    @Test
    void reuseShipmentAfterStatusUpdateFailure()
            throws SQLException {

        orderRepository.orders.add(
                createOrder("O001")
        );

        orderRepository.failUpdate = true;

        ShipmentProcessingResult firstResult =
                service.processPendingShipments(10);

        assertEquals(0, firstResult.successCount());
        assertEquals(1, firstResult.failureCount());
        assertEquals(1, firstResult.createdCount());

        assertEquals(
                1,
                shipmentRepository.savedShipments.size()
        );

        assertEquals(
                OrderStatus.RECEIPT_UPLOADED,
                orderRepository.orders.get(0).status()
        );

        // 주문 상태 변경 장애 복구
        orderRepository.failUpdate = false;

        ShipmentProcessingResult retryResult =
                service.processPendingShipments(10);

        assertEquals(1, retryResult.successCount());
        assertEquals(0, retryResult.failureCount());
        assertEquals(0, retryResult.createdCount());
        assertEquals(1, retryResult.reusedCount());

        // 신규 배송이 중복 생성되지 않아야 한다.
        assertEquals(
                1,
                shipmentRepository.savedShipments.size()
        );

        assertEquals(
                OrderStatus.SHIPPED,
                orderRepository.orders.get(0).status()
        );
    }

    @Test
    void continueProcessingAfterIndividualFailure()
            throws SQLException {

        orderRepository.orders.add(
                createOrder("O001")
        );

        orderRepository.orders.add(
                createOrder("O002")
        );

        shipmentRepository.failOrderId = "O001";

        ShipmentProcessingResult result =
                service.processPendingShipments(10);

        assertEquals(2, result.targetCount());
        assertEquals(1, result.successCount());
        assertEquals(1, result.failureCount());

        assertEquals(
                OrderStatus.RECEIPT_UPLOADED,
                orderRepository.orders.get(0).status()
        );

        assertEquals(
                OrderStatus.SHIPPED,
                orderRepository.orders.get(1).status()
        );
    }

    @Test
    void rejectInvalidProcessingLimit() {

        assertThrows(
                IllegalArgumentException.class,
                () -> service.processPendingShipments(0)
        );

        assertEquals(
                0,
                shipmentRepository.saveCalls
        );
    }

    @Test
    void skipAlreadyShippedOrder()
            throws SQLException {

        orderRepository.orders.add(
                changeStatus(
                        createOrder("O001"),
                        OrderStatus.SHIPPED
                )
        );

        ShipmentProcessingResult result =
                service.processPendingShipments(10);

        assertEquals(0, result.targetCount());
        assertEquals(0, shipmentRepository.saveCalls);
        assertEquals(0, orderRepository.updateCalls);
    }

    private static Order createOrder(String orderId) {

        return new Order(
                orderId,
                "TEST_KEY",
                "U001",
                "I001",
                "테스트고객",
                "테스트 주소",
                "노트북",
                "10000",
                OrderStatus.RECEIPT_UPLOADED
        );
    }

    private static Order changeStatus(
            Order order,
            OrderStatus status
    ) {

        return new Order(
                order.orderId(),
                order.applicantKey(),
                order.userId(),
                order.itemId(),
                order.name(),
                order.address(),
                order.itemName(),
                order.price(),
                status
        );
    }

    // 실제 DB 연결 방지
    private static OracleConnectionFactory
    createBlockedFactory(String table) {

        return new OracleConnectionFactory(
                new DatabaseConnectionInfo(
                        "jdbc:oracle:thin:@localhost:1521/XEPDB1",
                        "test",
                        "test-password",
                        table
                )
        ) {

            @Override
            public Connection getConnection() {

                throw new AssertionError(
                        "Database connection is forbidden in unit tests."
                );
            }
        };
    }

    // 테스트용 주문 Repository
    private static class FakeOrderRepository
            extends OrderRepository {

        private final List<Order> orders =
                new ArrayList<>();

        private boolean failUpdate = false;

        private int updateCalls = 0;

        FakeOrderRepository() {

            super(
                    createBlockedFactory("ORDER_TB"),
                    "TEST_KEY"
            );
        }

        @Override
        public Optional<OrderStatus> findStatusById(
                String orderId
        ) {

            return orders.stream()
                    .filter(order ->
                            order.orderId().equals(orderId)
                    )
                    .map(Order::status)
                    .findFirst();
        }

        @Override
        public List<Order> findByStatus(
                OrderStatus status
        ) {

            return orders.stream()
                    .filter(
                            order -> order.status() == status
                    )
                    .toList();
        }

        @Override
        public boolean updateStatus(
                String orderId,
                OrderStatus currentStatus,
                OrderStatus nextStatus
        ) {

            updateCalls++;

            if (failUpdate) {
                return false;
            }

            for (int i = 0; i < orders.size(); i++) {

                Order order = orders.get(i);

                if (order.orderId().equals(orderId)
                        && order.status() == currentStatus) {

                    orders.set(
                            i,
                            changeStatus(
                                    order,
                                    nextStatus
                            )
                    );

                    return true;
                }
            }

            return false;
        }
    }

    // 테스트용 배송 Repository
    private static class FakeShipmentRepository
            extends ShipmentRepository {

        private final Map<String, Shipment> savedShipments =
                new HashMap<>();

        private final ShipmentMapper mapper =
                new ShipmentMapper();

        private String failOrderId;

        private int saveCalls = 0;

        FakeShipmentRepository() {

            super(
                    createBlockedFactory("SHIPMENT_TB"),
                    "TEST_KEY"
            );
        }

        @Override
        public ShipmentSaveResult saveIfAbsent(
                Order order
        ) throws SQLException {

            saveCalls++;

            if (order.orderId().equals(failOrderId)) {

                throw new SQLException(
                        "Simulated shipment failure."
                );
            }

            Shipment existing =
                    savedShipments.get(
                            order.orderId()
                    );

            if (existing != null) {

                return new ShipmentSaveResult(
                        existing,
                        false
                );
            }

            String shipmentId =
                    String.format(
                            java.util.Locale.ROOT,
                            "S%03d",
                            savedShipments.size() + 1
                    );

            Shipment shipment =
                    mapper.map(
                            order,
                            shipmentId
                    );

            savedShipments.put(
                    order.orderId(),
                    shipment
            );

            return new ShipmentSaveResult(
                    shipment,
                    true
            );
        }
    }
}