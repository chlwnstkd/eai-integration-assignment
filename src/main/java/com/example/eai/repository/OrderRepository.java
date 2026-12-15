package com.example.eai.repository;

import com.example.eai.database.OracleConnectionFactory;
import com.example.eai.model.Order;
import com.example.eai.model.OrderData;
import com.example.eai.util.OrderIdGenerator;
import com.example.eai.model.OrderStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

public class OrderRepository {

    private static final Logger log =
            LoggerFactory.getLogger(OrderRepository.class);

    private static final String SELECT_IDS_SQL = """
            SELECT ORDER_ID
            FROM ORDER_TB
            WHERE APPLICANT_KEY = ?
            """;

    private static final String INSERT_SQL = """
            INSERT INTO ORDER_TB (
                ORDER_ID,
                APPLICANT_KEY,
                USER_ID,
                ITEM_ID,
                NAME,
                ADDRESS,
                ITEM_NAME,
                PRICE,
                STATUS
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String COUNT_BY_STATUS_SQL = """
        SELECT STATUS, COUNT(*) AS ORDER_COUNT
        FROM ORDER_TB
        WHERE APPLICANT_KEY = ?
        GROUP BY STATUS
        """;

    private static final String SELECT_BY_STATUS_SQL = """
        SELECT ORDER_ID,
               APPLICANT_KEY,
               USER_ID,
               ITEM_ID,
               NAME,
               ADDRESS,
               ITEM_NAME,
               PRICE,
               STATUS
        FROM ORDER_TB
        WHERE APPLICANT_KEY = ?
          AND STATUS = ?
        ORDER BY ORDER_ID
        """;

    private static final String UPDATE_STATUS_SQL = """
        UPDATE ORDER_TB
        SET STATUS = ?
        WHERE ORDER_ID = ?
          AND APPLICANT_KEY = ?
          AND STATUS = ?
        """;

    private final OracleConnectionFactory connectionFactory;

    private final String applicantKey;

    private final OrderIdGenerator idGenerator =
            new OrderIdGenerator();

    public OrderRepository(
            OracleConnectionFactory connectionFactory,
            String applicantKey
    ) {

        if (connectionFactory == null) {
            throw new IllegalArgumentException(
                    "Connection factory is required."
            );
        }

        if (applicantKey == null || applicantKey.isBlank()) {
            throw new IllegalArgumentException(
                    "Applicant key is required."
            );
        }

        this.connectionFactory = connectionFactory;
        this.applicantKey = applicantKey;
    }


    public boolean updateStatus(
            String orderId,
            OrderStatus currentStatus,
            OrderStatus nextStatus
    ) throws SQLException {

        if (orderId == null
                || !orderId.matches("[A-Z][0-9]{3}")
                || currentStatus == null
                || nextStatus == null) {

            throw new IllegalArgumentException(
                    "Valid order status information is required."
            );
        }

        boolean validTransition =
                (currentStatus == OrderStatus.RECEIVED
                        && nextStatus
                        == OrderStatus.RECEIPT_UPLOADED)
                        ||
                        (currentStatus == OrderStatus.RECEIPT_UPLOADED
                                && nextStatus == OrderStatus.SHIPPED);

        if (!validTransition) {

            throw new IllegalArgumentException(
                    "Invalid order status transition."
            );
        }

        try (Connection connection =
                     connectionFactory.getConnection();

             PreparedStatement statement =
                     connection.prepareStatement(
                             UPDATE_STATUS_SQL
                     )) {

            connection.setAutoCommit(false);

            try {

                statement.setString(1, nextStatus.name());
                statement.setString(2, orderId);
                statement.setString(3, applicantKey);
                statement.setString(4, currentStatus.name());

                statement.setQueryTimeout(15);

                int affectedRows =
                        statement.executeUpdate();

                if (affectedRows != 1) {

                    connection.rollback();

                    log.warn(
                            "Order status update rejected. OrderId: {}",
                            orderId
                    );

                    return false;
                }

                connection.commit();

                log.info(
                        "Order status updated. OrderId: {}, {} -> {}",
                        orderId,
                        currentStatus,
                        nextStatus
                );

                return true;

            } catch (SQLException | RuntimeException e) {

                try {

                    connection.rollback();

                } catch (SQLException rollbackError) {

                    e.addSuppressed(rollbackError);

                    log.error(
                            "Order status rollback failed."
                    );
                }

                throw e;
            }
        }
    }

    public List<Order> findByStatus(
            OrderStatus status
    ) throws SQLException {

        if (status == null) {

            throw new IllegalArgumentException(
                    "Order status is required."
            );
        }

        List<Order> orders = new ArrayList<>();

        try (Connection connection =
                     connectionFactory.getConnection();

             PreparedStatement statement =
                     connection.prepareStatement(
                             SELECT_BY_STATUS_SQL
                     )) {

            statement.setString(1, applicantKey);
            statement.setString(2, status.name());

            statement.setQueryTimeout(15);

            try (ResultSet resultSet =
                         statement.executeQuery()) {

                while (resultSet.next()) {

                    Order order = new Order(
                            resultSet.getString("ORDER_ID"),
                            resultSet.getString("APPLICANT_KEY"),
                            resultSet.getString("USER_ID"),
                            resultSet.getString("ITEM_ID"),
                            resultSet.getString("NAME"),
                            resultSet.getString("ADDRESS"),
                            resultSet.getString("ITEM_NAME"),
                            resultSet.getString("PRICE"),
                            OrderStatus.valueOf(
                                    resultSet.getString("STATUS")
                            )
                    );

                    orders.add(order);
                }
            }
        }

        log.info(
                "Orders selected. Status: {}, Count: {}",
                status,
                orders.size()
        );

        return List.copyOf(orders);
    }

    public synchronized List<Order> saveAll(
            List<OrderData> orderDataList
    ) throws SQLException {

        if (orderDataList == null) {
            throw new IllegalArgumentException(
                    "Order data is required."
            );
        }

        if (orderDataList.isEmpty()) {
            return List.of();
        }

        try (Connection connection =
                     connectionFactory.getConnection()) {

            connection.setAutoCommit(false);

            List<Order> savedOrders =
                    new ArrayList<>();

            try {

                // 1. 기존 주문 ID의 최대 번호 조회
                int lastNumber =
                        findLastOrderNumber(connection);

                // 2. ID 범위 초과 사전 확인
                if (orderDataList.size() > 999 - lastNumber) {
                    throw new IllegalStateException(
                            "Not enough ORDER_ID values."
                    );
                }

                log.info(
                        "Order transaction started. Count: {}",
                        orderDataList.size()
                );

                // 3. 주문 INSERT
                try (PreparedStatement statement =
                             connection.prepareStatement(
                                     INSERT_SQL
                             )) {

                    statement.setQueryTimeout(15);

                    for (OrderData data : orderDataList) {

                        String orderId =
                                idGenerator.generate(
                                        ++lastNumber
                                );

                        Order order = Order.from(
                                orderId,
                                applicantKey,
                                data
                        );

                        bindOrder(statement, order);

                        int affectedRows =
                                statement.executeUpdate();

                        if (affectedRows != 1) {
                            throw new SQLException(
                                    "Unexpected inserted row count."
                            );
                        }

                        savedOrders.add(order);
                    }
                }

                // 4. 정상적으로 저장한 결과 준비
                List<Order> result =
                        List.copyOf(savedOrders);

                // 5. DB 변경 확정
                connection.commit();

                log.info(
                        "Order transaction committed. Count: {}",
                        result.size()
                );

                return result;

            } catch (SQLException | RuntimeException e) {

                try {

                    connection.rollback();

                    log.warn(
                            "Order transaction rollback completed."
                    );

                } catch (SQLException rollbackError) {

                    e.addSuppressed(rollbackError);

                    log.error(
                            "Order transaction rollback failed."
                    );
                }

                throw e;
            }
        }
    }

    private int findLastOrderNumber(
            Connection connection
    ) throws SQLException {

        int maxNumber = 0;

        try (PreparedStatement statement =
                     connection.prepareStatement(
                             SELECT_IDS_SQL
                     )) {

            statement.setString(1, applicantKey);

            statement.setQueryTimeout(15);

            try (ResultSet resultSet =
                         statement.executeQuery()) {

                while (resultSet.next()) {

                    String orderId =
                            resultSet.getString("ORDER_ID");

                    // O 접두사를 사용하는 주문 ID만 확인
                    if (orderId != null
                            && orderId.matches("O[0-9]{3}")) {

                        int number =
                                idGenerator.extractNumber(
                                        orderId
                                );

                        maxNumber =
                                Math.max(maxNumber, number);
                    }
                }
            }
        }

        return maxNumber;
    }

    private void bindOrder(
            PreparedStatement statement,
            Order order
    ) throws SQLException {

        statement.setString(1, order.orderId());
        statement.setString(2, order.applicantKey());
        statement.setString(3, order.userId());
        statement.setString(4, order.itemId());
        statement.setString(5, order.name());
        statement.setString(6, order.address());
        statement.setString(7, order.itemName());
        statement.setString(8, order.price());
        statement.setString(9, order.status().name());
    }
    public Map<String, Long> countByStatus()
            throws SQLException {

        Map<String, Long> counts =
                new LinkedHashMap<>();

        for (OrderStatus status : OrderStatus.values()) {

            counts.put(
                    status.name(),
                    0L
            );
        }

        try (Connection connection =
                     connectionFactory.getConnection();

             PreparedStatement statement =
                     connection.prepareStatement(
                             COUNT_BY_STATUS_SQL
                     )) {

            statement.setString(
                    1,
                    applicantKey
            );

            statement.setQueryTimeout(15);

            try (ResultSet resultSet =
                         statement.executeQuery()) {

                while (resultSet.next()) {

                    String status =
                            resultSet.getString("STATUS");

                    long count =
                            resultSet.getLong("ORDER_COUNT");

                    String statusKey;

                    if (status == null) {

                        statusKey = "UNKNOWN";

                    } else {

                        try {

                            statusKey =
                                    OrderStatus.valueOf(status)
                                            .name();

                        } catch (IllegalArgumentException e) {

                            statusKey = "UNKNOWN";
                        }
                    }

                    counts.merge(
                            statusKey,
                            count,
                            Long::sum
                    );
                }
            }
        }

        return java.util.Collections.unmodifiableMap(
                counts
        );
    }
}