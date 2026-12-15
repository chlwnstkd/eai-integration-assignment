package com.example.eai.repository;

import com.example.eai.database.OracleConnectionFactory;
import com.example.eai.model.DatabaseConnectionInfo;
import com.example.eai.model.Order;
import com.example.eai.model.OrderStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ShipmentRepositoryTest {

    private final OracleConnectionFactory factory =
            new OracleConnectionFactory(
                    new DatabaseConnectionInfo(
                            "jdbc:oracle:thin:@localhost:1521/XEPDB1",
                            "test",
                            "test-password",
                            "SHIPMENT_TB"
                    )
            );

    private final ShipmentRepository repository =
            new ShipmentRepository(
                    factory,
                    "TEST_KEY"
            );

    @Test
    void rejectNullConnectionFactory() {

        assertThrows(
                NullPointerException.class,
                () -> new ShipmentRepository(
                        null,
                        "TEST_KEY"
                )
        );
    }

    @Test
    void rejectNullApplicantKey() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ShipmentRepository(
                        factory,
                        null
                )
        );
    }

    @Test
    void rejectBlankApplicantKey() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ShipmentRepository(
                        factory,
                        " "
                )
        );
    }

    @Test
    void rejectNullOrder() {

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.saveIfAbsent(null)
        );
    }

    @Test
    void rejectDifferentApplicantKey() {

        Order order = createOrder(
                "O001",
                "OTHER_KEY"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.saveIfAbsent(order)
        );
    }

    @Test
    void rejectInvalidOrderIdWhenSaving() {

        Order order = createOrder(
                "INVALID",
                "TEST_KEY"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.saveIfAbsent(order)
        );
    }

    @Test
    void rejectNullOrderIdWhenSearching() {

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.findByOrderId(null)
        );
    }

    @Test
    void rejectInvalidOrderIdWhenSearching() {

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.findByOrderId(
                        "INVALID"
                )
        );
    }

    private Order createOrder(
            String orderId,
            String applicantKey
    ) {

        return new Order(
                orderId,
                applicantKey,
                "U001",
                "I001",
                "테스트고객",
                "테스트 주소",
                "노트북",
                "10000",
                OrderStatus.RECEIPT_UPLOADED
        );
    }
}