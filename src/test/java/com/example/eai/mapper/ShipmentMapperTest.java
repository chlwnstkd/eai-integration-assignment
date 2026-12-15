package com.example.eai.mapper;

import com.example.eai.model.Order;
import com.example.eai.model.OrderStatus;
import com.example.eai.model.Shipment;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ShipmentMapperTest {

    private final ShipmentMapper mapper =
            new ShipmentMapper();

    private final Order order = new Order(
            "O015",
            "TEST_KEY",
            "U001",
            "I001",
            "테스트고객",
            "테스트 주소",
            "노트북",
            "10000",
            OrderStatus.RECEIPT_UPLOADED
    );

    @Test
    void mapOrderToShipment() {

        Shipment shipment = mapper.map(
                order,
                "S001"
        );

        assertEquals("S001", shipment.shipmentId());
        assertEquals("TEST_KEY", shipment.applicantKey());
        assertEquals("O015", shipment.orderId());
        assertEquals("I001", shipment.itemId());
        assertEquals("테스트 주소", shipment.address());
    }

    @Test
    void preserveOriginalOrderId() {

        Shipment shipment = mapper.map(
                order,
                "S063"
        );

        assertEquals(
                order.orderId(),
                shipment.orderId()
        );
    }

    @Test
    void rejectNullOrder() {

        assertThrows(
                IllegalArgumentException.class,
                () -> mapper.map(null, "S001")
        );
    }

    @Test
    void rejectInvalidShipmentId() {

        assertThrows(
                IllegalArgumentException.class,
                () -> mapper.map(order, "INVALID")
        );
    }

    @Test
    void preserveOriginalAddress() {

        Shipment shipment = mapper.map(
                order,
                "S001"
        );

        assertEquals(
                order.address(),
                shipment.address()
        );
    }
}