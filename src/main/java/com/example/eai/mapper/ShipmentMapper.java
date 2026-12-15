package com.example.eai.mapper;

import com.example.eai.model.Order;
import com.example.eai.model.Shipment;

public class ShipmentMapper {

    public Shipment map(
            Order order,
            String shipmentId
    ) {

        if (order == null) {

            throw new IllegalArgumentException(
                    "Order is required."
            );
        }

        return new Shipment(
                shipmentId,
                order.applicantKey(),
                order.orderId(),
                order.itemId(),
                order.address()
        );
    }
}