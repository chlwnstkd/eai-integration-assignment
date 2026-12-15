package com.example.eai.database;

import com.example.eai.model.DatabaseConnectionInfo;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public class OracleConnectionFactory {

    private static final String CONNECT_TIMEOUT = "10000";
    private static final String READ_TIMEOUT = "30000";

    private final DatabaseConnectionInfo databaseInfo;

    public OracleConnectionFactory(
            DatabaseConnectionInfo databaseInfo
    ) {

        if (databaseInfo == null) {
            throw new IllegalArgumentException(
                    "Database connection info is required."
            );
        }

        this.databaseInfo = databaseInfo;
    }

    public Connection getConnection()
            throws SQLException {

        Properties properties = new Properties();

        properties.setProperty(
                "user",
                databaseInfo.id()
        );

        properties.setProperty(
                "password",
                databaseInfo.password()
        );

        properties.setProperty(
                "oracle.net.CONNECT_TIMEOUT",
                CONNECT_TIMEOUT
        );

        properties.setProperty(
                "oracle.jdbc.ReadTimeout",
                READ_TIMEOUT
        );

        return DriverManager.getConnection(
                databaseInfo.url(),
                properties
        );
    }
}