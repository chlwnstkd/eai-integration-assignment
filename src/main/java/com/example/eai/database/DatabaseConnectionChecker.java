package com.example.eai.database;

import com.example.eai.model.DatabaseConnectionInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class DatabaseConnectionChecker {

    private static final Logger log =
            LoggerFactory.getLogger(
                    DatabaseConnectionChecker.class
            );

    public long check(
            DatabaseConnectionInfo databaseInfo,
            String applicantKey
    ) throws SQLException {

        if (applicantKey == null || applicantKey.isBlank()) {
            throw new IllegalArgumentException(
                    "Applicant key is required."
            );
        }

        String table = databaseInfo.table();

        String sql = switch (table) {

            case "ORDER_TB" ->
                    """
                    SELECT COUNT(*)
                    FROM ORDER_TB
                    WHERE APPLICANT_KEY = ?
                    """;

            case "SHIPMENT_TB" ->
                    """
                    SELECT COUNT(*)
                    FROM SHIPMENT_TB
                    WHERE APPLICANT_KEY = ?
                    """;

            default ->
                    throw new IllegalArgumentException(
                            "Unsupported database table."
                    );
        };

        OracleConnectionFactory connectionFactory =
                new OracleConnectionFactory(databaseInfo);

        log.info("Connecting to database for {}.", table);

        try (Connection connection =
                     connectionFactory.getConnection()) {

            log.info("Database connected: {}", table);

            try (PreparedStatement statement =
                         connection.prepareStatement(sql)) {

                statement.setString(1, applicantKey);

                statement.setQueryTimeout(15);

                try (ResultSet resultSet =
                             statement.executeQuery()) {

                    if (!resultSet.next()) {
                        throw new SQLException(
                                "Count query returned no result."
                        );
                    }

                    long count = resultSet.getLong(1);

                    log.info(
                            "{} SELECT successful. Applicant row count: {}",
                            table,
                            count
                    );

                    return count;
                }
            }

        } catch (SQLException e) {

            log.error(
                    "{} database check failed. SQLState: {}, ErrorCode: {}",
                    table,
                    e.getSQLState(),
                    e.getErrorCode()
            );

            throw e;
        }
    }
}