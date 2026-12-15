package com.example.eai.mapper;

import com.example.eai.model.CustomerInfo;
import com.example.eai.model.ItemInfo;
import com.example.eai.model.OrderData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class OrderMapper {

    public List<OrderData> map(
            List<CustomerInfo> customers,
            List<ItemInfo> items
    ) {

        if (customers == null || customers.isEmpty()) {
            throw new IllegalArgumentException(
                    "Customer data is required."
            );
        }

        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException(
                    "Item data is required."
            );
        }

        Map<String, CustomerInfo> customerMap =
                new HashMap<>();

        // 1. 고객 정보를 USER_ID 기준으로 저장
        for (CustomerInfo customer : customers) {

            CustomerInfo previous =
                    customerMap.putIfAbsent(
                            customer.userId(),
                            customer
                    );

            if (previous != null) {
                throw new IllegalArgumentException(
                        "Duplicate customer USER_ID."
                );
            }
        }

        List<OrderData> orders =
                new ArrayList<>();

        // 2. 상품 정보와 고객 정보 결합
        for (ItemInfo item : items) {

            CustomerInfo customer =
                    customerMap.get(item.userId());

            if (customer == null) {
                throw new IllegalArgumentException(
                        "Customer not found for item."
                );
            }

            // 3. 결합된 주문 객체 생성
            OrderData order = new OrderData(
                    item.userId(),
                    item.itemId(),
                    customer.name(),
                    customer.address(),
                    item.itemName(),
                    item.price()
            );

            orders.add(order);
        }

        return List.copyOf(orders);
    }
}