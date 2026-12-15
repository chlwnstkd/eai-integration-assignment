package com.example.eai.database;

import com.example.eai.model.DatabaseConnectionInfo;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseConnectionCheckerTest {

    private final DatabaseConnectionChecker checker =
            new DatabaseConnectionChecker();

    @Test
    void rejectUnsupportedTable() {

        DatabaseConnectionInfo databaseInfo =
                createTestInfo("UNKNOWN_TB");

        assertThrows(
                IllegalArgumentException.class,
                () -> checker.check(
                        databaseInfo,
                        "TEST_KEY"
                )
        );
    }

    @Test
    void rejectEmptyApplicantKey() {

        DatabaseConnectionInfo databaseInfo =
                createTestInfo("ORDER_TB");

        assertThrows(
                IllegalArgumentException.class,
                () -> checker.check(
                        databaseInfo,
                        ""
                )
        );
    }

    @Test
    void rejectNullApplicantKey() {

        DatabaseConnectionInfo databaseInfo =
                createTestInfo("ORDER_TB");

        assertThrows(
                IllegalArgumentException.class,
                () -> checker.check(
                        databaseInfo,
                        null
                )
        );
    }

    @Test
    void rejectNullConnectionInfo() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new OracleConnectionFactory(null)
        );
    }

    private DatabaseConnectionInfo createTestInfo(
            String table
    ) {

        return new DatabaseConnectionInfo(
                "jdbc:oracle:thin:@localhost:1521:TEST",
                "test",
                "test-password",
                table
        );
    }
}