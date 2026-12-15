package com.example.eai.mapper;

import com.example.eai.model.CustomerInfo;
import com.example.eai.model.ItemInfo;
import com.example.eai.model.MappingErrorCode;
import com.example.eai.model.OrderData;
import com.example.eai.model.OrderMappingError;
import com.example.eai.model.OrderMappingResult;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class OrderMapper {

    public OrderMappingResult map(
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

        // 1. 고객 정보 Map 생성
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

        // 2. 정상 주문 및 오류 목록 생성
        List<OrderData> orders = new ArrayList<>();

        List<OrderMappingError> errors =
                new ArrayList<>();

        // 3. 전체 상품 데이터 매핑
        for (int i = 0; i < items.size(); i++) {

            ItemInfo item = items.get(i);

            CustomerInfo customer =
                    customerMap.get(item.userId());

            // 4. 고객 정보가 없는 상품 처리
            if (customer == null) {

                OrderMappingError error =
                        new OrderMappingError(
                                i + 1,
                                item,
                                MappingErrorCode.CUSTOMER_NOT_FOUND,
                                "Customer not found for item."
                        );

                errors.add(error);

                continue;
            }

            // 5. 정상 주문 객체 생성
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

        // 6. 전체 매핑 결과 반환
        return new OrderMappingResult(
                orders,
                errors
        );
    }
}