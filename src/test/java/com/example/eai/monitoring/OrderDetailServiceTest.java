package com.example.eai.monitoring;

import com.example.eai.database.OracleConnectionFactory;
import com.example.eai.model.DatabaseConnectionInfo;
import com.example.eai.model.OrderStatus;
import com.example.eai.model.Shipment;
import com.example.eai.repository.OrderRepository;
import com.example.eai.repository.ReceiptHistoryRepository;
import com.example.eai.repository.ShipmentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class OrderDetailServiceTest {

    @TempDir
    Path tempDirectory;

    @Test
    void returnHeldReceiptOrder()
            throws Exception {

        ReceiptHistoryRepository history =
                createHistory();

        history.holdLegacyOrder("O001");

        OrderDetailService service =
                createService(
                        OrderStatus.RECEIVED,
                        null,
                        history,
                        new IntegrationErrorHistory()
                );

        OrderDetailResponse result =
                service.findByOrderId("O001")
                        .orElseThrow();

        assertTrue(result.orderSaved());

        assertFalse(result.receiptCompleted());

        assertFalse(result.shipmentCompleted());

        assertTrue(result.receiptReviewRequired());

        assertEquals(
                "LEGACY_TRANSFER_UNVERIFIED",
                result.receiptHistory().reasonCode()
        );
    }

    @Test
    void returnCompletedOrder()
            throws Exception {

        OrderDetailService service =
                createService(
                        OrderStatus.SHIPPED,
                        createShipment(),
                        createHistory(),
                        new IntegrationErrorHistory()
                );

        OrderDetailResponse result =
                service.findByOrderId("O001")
                        .orElseThrow();

        assertTrue(result.integrationCompleted());

        assertTrue(result.receiptCompleted());

        assertTrue(result.shipmentCompleted());

        assertTrue(result.shipmentRecordConsistent());

        assertEquals(
                "S001",
                result.shipmentId()
        );
    }

    @Test
    void detectMissingShipmentRecord()
            throws Exception {

        OrderDetailService service =
                createService(
                        OrderStatus.SHIPPED,
                        null,
                        createHistory(),
                        new IntegrationErrorHistory()
                );

        OrderDetailResponse result =
                service.findByOrderId("O001")
                        .orElseThrow();

        assertFalse(
                result.shipmentRecordConsistent()
        );
    }

    @Test
    void detectShipmentStatusNotUpdated()
            throws Exception {

        OrderDetailService service =
                createService(
                        OrderStatus.RECEIVED,
                        createShipment(),
                        createHistory(),
                        new IntegrationErrorHistory()
                );

        OrderDetailResponse result =
                service.findByOrderId("O001")
                        .orElseThrow();

        assertFalse(
                result.shipmentRecordConsistent()
        );

        assertEquals(
                "S001",
                result.shipmentId()
        );
    }

    @Test
    void returnEmptyForMissingOrder()
            throws Exception {

        OrderDetailService service =
                createService(
                        null,
                        null,
                        createHistory(),
                        new IntegrationErrorHistory()
                );

        assertTrue(
                service.findByOrderId("O999")
                        .isEmpty()
        );
    }

    @Test
    void returnOrderSpecificErrors()
            throws Exception {

        IntegrationErrorHistory errors =
                new IntegrationErrorHistory();

        errors.record(
                "O001",
                IntegrationType.RECEIPT,
                "FTP_UPLOAD",
                "IO_ERROR"
        );

        errors.record(
                "O002",
                IntegrationType.SHIPMENT,
                "SHIPMENT_SAVE",
                "DATABASE_ERROR"
        );

        OrderDetailService service =
                createService(
                        OrderStatus.RECEIVED,
                        null,
                        createHistory(),
                        errors
                );

        OrderDetailResponse result =
                service.findByOrderId("O001")
                        .orElseThrow();

        assertEquals(
                1,
                result.recentErrors().size()
        );

        assertEquals(
                "O001",
                result.recentErrors().get(0).orderId()
        );
    }

    private ReceiptHistoryRepository createHistory() {

        return new ReceiptHistoryRepository(
                tempDirectory,
                "TEST_KEY"
        );
    }

    private Shipment createShipment() {

        return new Shipment(
                "S001",
                "TEST_KEY",
                "O001",
                "I001",
                "테스트주소"
        );
    }

    private OrderDetailService createService(
            OrderStatus status,
            Shipment shipment,
            ReceiptHistoryRepository history,
            IntegrationErrorHistory errors
    ) {

        OrderRepository orderRepository =
                new OrderRepository(
                        blockedFactory("ORDER_TB"),
                        "TEST_KEY"
                ) {

                    @Override
                    public Optional<OrderStatus>
                    findStatusById(String orderId) {

                        return Optional.ofNullable(status);
                    }
                };

        ShipmentRepository shipmentRepository =
                new ShipmentRepository(
                        blockedFactory("SHIPMENT_TB"),
                        "TEST_KEY"
                ) {

                    @Override
                    public Optional<Shipment>
                    findByOrderId(String orderId) {

                        return Optional.ofNullable(shipment);
                    }
                };

        return new OrderDetailService(
                orderRepository,
                shipmentRepository,
                history,
                errors
        );
    }

    private OracleConnectionFactory blockedFactory(
            String table
    ) {

        return new OracleConnectionFactory(
                new DatabaseConnectionInfo(
                        "jdbc:oracle:thin:@localhost:1521/XEPDB1",
                        "test",
                        "test",
                        table
                )
        ) {

            @Override
            public Connection getConnection() {

                throw new AssertionError(
                        "Real DB access is not allowed."
                );
            }
        };
    }
}