package com.example.eai.bootstrap;

import com.example.eai.model.ConnectionInfo;
import com.example.eai.model.DatabaseConnectionInfo;
import com.example.eai.model.FtpConnectionInfo;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ApplicationContextTest {

    private final ConnectionInfo connectionInfo =
            new ConnectionInfo(
                    "TEST_KEY",
                    new DatabaseConnectionInfo(
                            "jdbc:oracle:thin:@localhost:1521:TEST",
                            "test",
                            "test-password",
                            "ORDER_TB"
                    ),
                    new DatabaseConnectionInfo(
                            "jdbc:oracle:thin:@localhost:1521:TEST",
                            "test",
                            "test-password",
                            "SHIPMENT_TB"
                    ),
                    new FtpConnectionInfo(
                            "localhost",
                            21,
                            "test",
                            "test-password",
                            "/test"
                    )
            );

    @Test
    void createValidContext() {

        String xml = "<ROOT><HEADER/></ROOT>";

        ApplicationContext context =
                new ApplicationContext(
                        connectionInfo,
                        xml
                );

        assertEquals(
                connectionInfo,
                context.connectionInfo()
        );

        assertEquals(
                xml,
                context.sampleXml()
        );
    }

    @Test
    void rejectNullConnectionInfo() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ApplicationContext(
                        null,
                        "<ROOT/>"
                )
        );
    }

    @Test
    void rejectEmptyXml() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ApplicationContext(
                        connectionInfo,
                        ""
                )
        );
    }

    @Test
    void hideSensitiveInformation() {

        ApplicationContext context =
                new ApplicationContext(
                        connectionInfo,
                        "<ROOT>PRIVATE_DATA</ROOT>"
                );

        String result = context.toString();

        assertEquals(
                "ApplicationContext[REDACTED]",
                result
        );

        assertFalse(result.contains("test-password"));
        assertFalse(result.contains("PRIVATE_DATA"));
        assertFalse(result.contains("TEST_KEY"));
    }
}