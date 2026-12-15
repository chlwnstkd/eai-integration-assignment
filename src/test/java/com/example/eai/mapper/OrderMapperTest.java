package com.example.eai.mapper;

import com.example.eai.model.CustomerInfo;
import com.example.eai.model.ItemInfo;
import com.example.eai.model.OrderData;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OrderMapperTest {

    private final OrderMapper mapper =
            new OrderMapper();

    private final CustomerInfo customer =
            new CustomerInfo(
                    "U001",
                    "홍길동",
                    "테스트 주소"
            );

    private final ItemInfo item =
            new ItemInfo(
                    "U001",
                    "I001",
                    "노트북",
                    "10000"
            );

    @Test
    void mapOrderSuccessfully() {

        List<OrderData> orders =
                mapper.map(
                        List.of(customer),
                        List.of(item)
                );

        assertEquals(1, orders.size());

        OrderData order = orders.get(0);

        assertEquals("U001", order.userId());
        assertEquals("I001", order.itemId());
        assertEquals("홍길동", order.name());
        assertEquals("테스트 주소", order.address());
        assertEquals("노트북", order.itemName());
        assertEquals("10000", order.price());
    }

    @Test
    void mapMultipleItemsForSameCustomer() {

        ItemInfo secondItem = new ItemInfo(
                "U001",
                "I002",
                "마우스",
                "2000"
        );

        List<OrderData> orders =
                mapper.map(
                        List.of(customer),
                        List.of(item, secondItem)
                );

        assertEquals(2, orders.size());

        assertEquals(
                "홍길동",
                orders.get(0).name()
        );

        assertEquals(
                "홍길동",
                orders.get(1).name()
        );

        assertEquals(
                "I002",
                orders.get(1).itemId()
        );
    }

    @Test
    void rejectMissingCustomer() {

        ItemInfo unknownItem = new ItemInfo(
                "U999",
                "I001",
                "노트북",
                "10000"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> mapper.map(
                        List.of(customer),
                        List.of(unknownItem)
                )
        );
    }

    @Test
    void rejectDuplicateCustomer() {

        CustomerInfo duplicate =
                new CustomerInfo(
                        "U001",
                        "김철수",
                        "다른 주소"
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> mapper.map(
                        List.of(customer, duplicate),
                        List.of(item)
                )
        );
    }

    @Test
    void rejectEmptyCustomers() {

        assertThrows(
                IllegalArgumentException.class,
                () -> mapper.map(
                        List.of(),
                        List.of(item)
                )
        );
    }

    @Test
    void rejectEmptyItems() {

        assertThrows(
                IllegalArgumentException.class,
                () -> mapper.map(
                        List.of(customer),
                        List.of()
                )
        );
    }
}