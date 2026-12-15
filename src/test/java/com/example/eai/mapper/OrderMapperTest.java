package com.example.eai.mapper;

import com.example.eai.model.CustomerInfo;
import com.example.eai.model.ItemInfo;
import com.example.eai.model.MappingErrorCode;
import com.example.eai.model.OrderData;
import com.example.eai.model.OrderMappingResult;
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

        OrderMappingResult result =
                mapper.map(
                        List.of(customer),
                        List.of(item)
                );

        assertEquals(1, result.successCount());
        assertEquals(0, result.failureCount());

        OrderData order = result.orders().get(0);

        assertEquals("U001", order.userId());
        assertEquals("I001", order.itemId());
        assertEquals("홍길동", order.name());
        assertEquals("테스트 주소", order.address());
        assertEquals("노트북", order.itemName());
        assertEquals("10000", order.price());

        assertFalse(result.hasErrors());
    }

    @Test
    void mapMultipleItemsForSameCustomer() {

        ItemInfo secondItem = new ItemInfo(
                "U001",
                "I002",
                "마우스",
                "2000"
        );

        OrderMappingResult result =
                mapper.map(
                        List.of(customer),
                        List.of(item, secondItem)
                );

        assertEquals(2, result.successCount());
        assertEquals(0, result.failureCount());

        assertEquals(
                "홍길동",
                result.orders().get(0).name()
        );

        assertEquals(
                "홍길동",
                result.orders().get(1).name()
        );
    }

    @Test
    void recordMissingCustomerError() {

        ItemInfo unknownItem = new ItemInfo(
                "U999",
                "I002",
                "키보드",
                "5000"
        );

        OrderMappingResult result =
                mapper.map(
                        List.of(customer),
                        List.of(unknownItem)
                );

        assertEquals(0, result.successCount());
        assertEquals(1, result.failureCount());
        assertTrue(result.hasErrors());

        assertEquals(
                MappingErrorCode.CUSTOMER_NOT_FOUND,
                result.errors().get(0).errorCode()
        );

        assertEquals(
                unknownItem,
                result.errors().get(0).item()
        );

        assertEquals(
                1,
                result.errors().get(0).itemNumber()
        );
    }

    @Test
    void continueMappingAfterMissingCustomer() {

        ItemInfo unknownItem = new ItemInfo(
                "U999",
                "I002",
                "키보드",
                "5000"
        );

        ItemInfo secondValidItem = new ItemInfo(
                "U001",
                "I003",
                "마우스",
                "2000"
        );

        OrderMappingResult result =
                mapper.map(
                        List.of(customer),
                        List.of(
                                item,
                                unknownItem,
                                secondValidItem
                        )
                );

        assertEquals(2, result.successCount());
        assertEquals(1, result.failureCount());
        assertEquals(3, result.totalCount());

        assertEquals(
                2,
                result.errors().get(0).itemNumber()
        );

        assertEquals(
                "I003",
                result.orders().get(1).itemId()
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

    @Test
    void returnUnmodifiableResultLists() {

        OrderMappingResult result =
                mapper.map(
                        List.of(customer),
                        List.of(item)
                );

        assertThrows(
                UnsupportedOperationException.class,
                () -> result.orders().clear()
        );

        assertThrows(
                UnsupportedOperationException.class,
                () -> result.errors().clear()
        );
    }
}