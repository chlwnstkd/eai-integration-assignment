package com.example.eai.service;

import com.example.eai.database.OracleConnectionFactory;
import com.example.eai.model.DatabaseConnectionInfo;
import com.example.eai.model.OrderStatus;
import com.example.eai.repository.OrderRepository;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class OrderStatusServiceTest {

    @Test
    void completeReceiptFirst()
            throws Exception {

        FakeOrderRepository repository =
                new FakeOrderRepository(
                        OrderStatus.RECEIVED
                );

        OrderStatusService service =
                new OrderStatusService(repository);

        assertTrue(
                service.completeReceipt(
                        "O001",
                        OrderStatus.RECEIVED
                )
        );

        assertEquals(
                OrderStatus.RECEIPT_UPLOADED,
                repository.status
        );

        assertTrue(
                service.completeShipment(
                        "O001",
                        repository.status
                )
        );

        assertEquals(
                OrderStatus.SHIPPED,
                repository.status
        );
    }

    @Test
    void completeShipmentFirst()
            throws Exception {

        FakeOrderRepository repository =
                new FakeOrderRepository(
                        OrderStatus.RECEIVED
                );

        OrderStatusService service =
                new OrderStatusService(repository);

        assertTrue(
                service.completeShipment(
                        "O001",
                        OrderStatus.RECEIVED
                )
        );

        assertEquals(
                OrderStatus.SHIPMENT_SAVED,
                repository.status
        );

        assertTrue(
                service.completeReceipt(
                        "O001",
                        repository.status
                )
        );

        assertEquals(
                OrderStatus.SHIPPED,
                repository.status
        );
    }

    @Test
    void recoverReceiptStatusConflict()
            throws Exception {

        FakeOrderRepository repository =
                new FakeOrderRepository(
                        OrderStatus.SHIPMENT_SAVED
                );

        OrderStatusService service =
                new OrderStatusService(repository);

        assertTrue(
                service.completeReceipt(
                        "O001",
                        OrderStatus.RECEIVED
                )
        );

        assertEquals(
                OrderStatus.SHIPPED,
                repository.status
        );

        assertEquals(2, repository.updateCalls);
    }

    @Test
    void recoverShipmentStatusConflict()
            throws Exception {

        FakeOrderRepository repository =
                new FakeOrderRepository(
                        OrderStatus.RECEIPT_UPLOADED
                );

        OrderStatusService service =
                new OrderStatusService(repository);

        assertTrue(
                service.completeShipment(
                        "O001",
                        OrderStatus.RECEIVED
                )
        );

        assertEquals(
                OrderStatus.SHIPPED,
                repository.status
        );

        assertEquals(2, repository.updateCalls);
    }

    @Test
    void recognizeAlreadyCompletedStatus()
            throws Exception {

        FakeOrderRepository repository =
                new FakeOrderRepository(
                        OrderStatus.SHIPPED
                );

        OrderStatusService service =
                new OrderStatusService(repository);

        assertTrue(
                service.completeReceipt(
                        "O001",
                        OrderStatus.RECEIVED
                )
        );

        assertEquals(
                OrderStatus.SHIPPED,
                repository.status
        );

        assertEquals(1, repository.updateCalls);
    }

    @Test
    void stopAfterMaximumAttempts()
            throws Exception {

        FakeOrderRepository repository =
                new FakeOrderRepository(
                        OrderStatus.RECEIVED
                );

        repository.rejectUpdates = true;

        OrderStatusService service =
                new OrderStatusService(repository);

        assertFalse(
                service.completeReceipt(
                        "O001",
                        OrderStatus.RECEIVED
                )
        );

        assertEquals(3, repository.updateCalls);

        assertEquals(
                OrderStatus.RECEIVED,
                repository.status
        );
    }

    @Test
    void rejectMissingOrder() {

        FakeOrderRepository repository =
                new FakeOrderRepository(
                        OrderStatus.RECEIVED
                );

        repository.missing = true;

        OrderStatusService service =
                new OrderStatusService(repository);

        assertThrows(
                IllegalStateException.class,
                () -> service.completeShipment(
                        "O001",
                        OrderStatus.RECEIVED
                )
        );
    }

    @Test
    void completeBothIntegrationsConcurrently()
            throws Exception {

        FakeOrderRepository repository =
                new FakeOrderRepository(
                        OrderStatus.RECEIVED
                );

        OrderStatusService receiptService =
                new OrderStatusService(repository);

        OrderStatusService shipmentService =
                new OrderStatusService(repository);

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch startSignal =
                new CountDownLatch(1);

        try {

            Future<Boolean> receiptFuture =
                    executor.submit(() -> {

                        startSignal.await();

                        return receiptService.completeReceipt(
                                "O001",
                                OrderStatus.RECEIVED
                        );
                    });

            Future<Boolean> shipmentFuture =
                    executor.submit(() -> {

                        startSignal.await();

                        return shipmentService.completeShipment(
                                "O001",
                                OrderStatus.RECEIVED
                        );
                    });

            startSignal.countDown();

            assertTrue(
                    receiptFuture.get(
                            5,
                            TimeUnit.SECONDS
                    )
            );

            assertTrue(
                    shipmentFuture.get(
                            5,
                            TimeUnit.SECONDS
                    )
            );

            assertEquals(
                    OrderStatus.SHIPPED,
                    repository.status
            );

            assertEquals(
                    3,
                    repository.updateCalls
            );

        } finally {

            executor.shutdownNow();
        }
    }

    private static class FakeOrderRepository
            extends OrderRepository {

        private OrderStatus status;

        private int updateCalls;

        private boolean rejectUpdates;

        private boolean missing;

        FakeOrderRepository(
                OrderStatus initialStatus
        ) {

            super(
                    new OracleConnectionFactory(
                            new DatabaseConnectionInfo(
                                    "jdbc:oracle:thin:@localhost:1521/XEPDB1",
                                    "test",
                                    "test",
                                    "ORDER_TB"
                            )
                    ) {

                        @Override
                        public Connection getConnection() {

                            throw new AssertionError(
                                    "Real DB access is not allowed."
                            );
                        }
                    },
                    "TEST_KEY"
            );

            this.status = initialStatus;
        }

        @Override
        public synchronized boolean updateStatus(
                String orderId,
                OrderStatus currentStatus,
                OrderStatus nextStatus
        ) {

            updateCalls++;

            if (rejectUpdates
                    || missing
                    || status != currentStatus) {

                return false;
            }

            if (!status.canTransitionTo(nextStatus)) {

                throw new IllegalArgumentException(
                        "Invalid test status transition."
                );
            }

            status = nextStatus;

            return true;
        }

        @Override
        public synchronized Optional<OrderStatus>
        findStatusById(String orderId) {

            if (missing) {

                return Optional.empty();
            }

            return Optional.of(status);
        }
    }
}