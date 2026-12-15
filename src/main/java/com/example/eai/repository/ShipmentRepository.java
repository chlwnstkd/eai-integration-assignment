package com.example.eai.repository;

import com.example.eai.database.OracleConnectionFactory;
import com.example.eai.mapper.ShipmentMapper;
import com.example.eai.model.Order;
import com.example.eai.model.Shipment;
import com.example.eai.model.ShipmentSaveResult;
import com.example.eai.util.ShipmentIdGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;

public class ShipmentRepository {

    private static final Logger log =
            LoggerFactory.getLogger(
                    ShipmentRepository.class
            );

    private static final String SELECT_BY_ORDER_SQL = """
            SELECT SHIPMENT_ID, APPLICANT_KEY,
                   ORDER_ID, ITEM_ID, ADDRESS
            FROM SHIPMENT_TB
            WHERE APPLICANT_KEY = ?
              AND ORDER_ID = ?
            """;

    private static final String SELECT_IDS_SQL = """
            SELECT SHIPMENT_ID
            FROM SHIPMENT_TB
            WHERE APPLICANT_KEY = ?
            """;

    private static final String INSERT_SQL = """
            INSERT INTO SHIPMENT_TB (
                SHIPMENT_ID,
                APPLICANT_KEY,
                ORDER_ID,
                ITEM_ID,
                ADDRESS
            )
            VALUES (?, ?, ?, ?, ?)
            """;

    private final OracleConnectionFactory connectionFactory;

    private final String applicantKey;

    private final ShipmentIdGenerator idGenerator =
            new ShipmentIdGenerator();

    private final ShipmentMapper shipmentMapper =
            new ShipmentMapper();

    public ShipmentRepository(
            OracleConnectionFactory connectionFactory,
            String applicantKey
    ) {

        this.connectionFactory =
                Objects.requireNonNull(connectionFactory);

        if (applicantKey == null
                || applicantKey.isBlank()) {

            throw new IllegalArgumentException(
                    "Applicant key is required."
            );
        }

        this.applicantKey = applicantKey;
    }

    public synchronized ShipmentSaveResult saveIfAbsent(
            Order order
    ) throws SQLException {

        // 1. 입력 데이터 검증
        validateOrder(order);

        try (Connection connection =
                     connectionFactory.getConnection()) {

            // 2. 트랜잭션 시작
            connection.setAutoCommit(false);

            try {

                // 3. 동일 주문의 기존 배송 데이터 조회
                Optional<Shipment> existing =
                        findByOrderId(
                                connection,
                                order.orderId()
                        );

                // 4. 기존 배송 데이터가 존재하는 경우
                if (existing.isPresent()) {

                    Shipment shipment = existing.get();

                    validateExistingShipment(
                            shipment,
                            order
                    );

                    connection.commit();

                    log.info(
                            "Existing shipment found. OrderId: {}, ShipmentId: {}",
                            order.orderId(),
                            shipment.shipmentId()
                    );

                    return new ShipmentSaveResult(
                            shipment,
                            false
                    );
                }

                // 5. 기존 배송 번호 중 최댓값 조회
                int lastNumber =
                        findLastShipmentNumber(
                                connection
                        );

                // 6. 신규 배송 ID 생성
                String shipmentId =
                        idGenerator.generate(
                                lastNumber + 1
                        );

                // 7. 주문 데이터를 배송 데이터로 변환
                Shipment shipment =
                        shipmentMapper.map(
                                order,
                                shipmentId
                        );

                // 8. 배송 DB INSERT
                insertShipment(
                        connection,
                        shipment
                );

                // 9. 트랜잭션 확정
                connection.commit();

                log.info(
                        "Shipment saved. OrderId: {}, ShipmentId: {}",
                        shipment.orderId(),
                        shipment.shipmentId()
                );

                return new ShipmentSaveResult(
                        shipment,
                        true
                );

            } catch (SQLException | RuntimeException e) {

                try {

                    connection.rollback();

                    log.warn(
                            "Shipment transaction rollback completed."
                    );

                } catch (SQLException rollbackError) {

                    e.addSuppressed(rollbackError);

                    log.error(
                            "Shipment transaction rollback failed."
                    );
                }

                throw e;
            }
        }
    }

    public Optional<Shipment> findByOrderId(
            String orderId
    ) throws SQLException {

        validateOrderId(orderId);

        try (Connection connection =
                     connectionFactory.getConnection()) {

            return findByOrderId(
                    connection,
                    orderId
            );
        }
    }

    private Optional<Shipment> findByOrderId(
            Connection connection,
            String orderId
    ) throws SQLException {

        try (PreparedStatement statement =
                     connection.prepareStatement(
                             SELECT_BY_ORDER_SQL
                     )) {

            statement.setString(1, applicantKey);
            statement.setString(2, orderId);

            statement.setQueryTimeout(15);

            try (ResultSet resultSet =
                         statement.executeQuery()) {

                if (!resultSet.next()) {

                    return Optional.empty();
                }

                Shipment shipment =
                        new Shipment(
                                resultSet.getString(
                                        "SHIPMENT_ID"
                                ),
                                resultSet.getString(
                                        "APPLICANT_KEY"
                                ),
                                resultSet.getString(
                                        "ORDER_ID"
                                ),
                                resultSet.getString(
                                        "ITEM_ID"
                                ),
                                resultSet.getString(
                                        "ADDRESS"
                                )
                        );

                // 동일 주문의 배송 데이터가
                // 여러 건 존재하면 데이터 불일치로 판단
                if (resultSet.next()) {

                    throw new IllegalStateException(
                            "Duplicate shipments detected."
                    );
                }

                return Optional.of(shipment);
            }
        }
    }

    private int findLastShipmentNumber(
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

                    String shipmentId =
                            resultSet.getString(
                                    "SHIPMENT_ID"
                            );

                    int number =
                            idGenerator.extractNumber(
                                    shipmentId
                            );

                    maxNumber = Math.max(
                            maxNumber,
                            number
                    );
                }
            }
        }

        return maxNumber;
    }

    private void insertShipment(
            Connection connection,
            Shipment shipment
    ) throws SQLException {

        try (PreparedStatement statement =
                     connection.prepareStatement(
                             INSERT_SQL
                     )) {

            statement.setString(
                    1,
                    shipment.shipmentId()
            );

            statement.setString(
                    2,
                    shipment.applicantKey()
            );

            statement.setString(
                    3,
                    shipment.orderId()
            );

            statement.setString(
                    4,
                    shipment.itemId()
            );

            statement.setString(
                    5,
                    shipment.address()
            );

            statement.setQueryTimeout(15);

            int affectedRows =
                    statement.executeUpdate();

            if (affectedRows != 1) {

                throw new SQLException(
                        "Shipment insert count mismatch."
                );
            }
        }
    }

    private void validateOrder(Order order) {

        if (order == null) {

            throw new IllegalArgumentException(
                    "Order is required."
            );
        }

        validateOrderId(order.orderId());

        if (!applicantKey.equals(
                order.applicantKey()
        )) {

            throw new IllegalArgumentException(
                    "Applicant key mismatch."
            );
        }
    }

    private void validateOrderId(String orderId) {

        if (orderId == null
                || !orderId.matches("[A-Z][0-9]{3}")) {

            throw new IllegalArgumentException(
                    "Invalid ORDER_ID."
            );
        }
    }

    private void validateExistingShipment(
            Shipment shipment,
            Order order
    ) {

        boolean matched =
                Objects.equals(
                        shipment.applicantKey(),
                        order.applicantKey()
                )
                        && Objects.equals(
                        shipment.orderId(),
                        order.orderId()
                )
                        && Objects.equals(
                        shipment.itemId(),
                        order.itemId()
                )
                        && Objects.equals(
                        shipment.address(),
                        order.address()
                );

        if (!matched) {

            throw new IllegalStateException(
                    "Existing shipment data mismatch."
            );
        }
    }
}