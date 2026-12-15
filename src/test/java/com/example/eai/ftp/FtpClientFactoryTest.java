package com.example.eai.ftp;

import com.example.eai.model.FtpConnectionInfo;
import org.apache.commons.net.ftp.FTPClient;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FtpClientFactoryTest {

    @Test
    void rejectNullConnectionInfo() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new FtpClientFactory(null)
        );
    }

    @Test
    void rejectInvalidFtpUrl() {

        FtpConnectionInfo info =
                new FtpConnectionInfo(
                        "https://example.com",
                        21,
                        "test",
                        "test-password",
                        "/test"
                );

        FtpClientFactory factory =
                new FtpClientFactory(info);

        assertThrows(
                IllegalArgumentException.class,
                factory::connect
        );
    }

    @Test
    void rejectEmptyFtpHost() {

        FtpConnectionInfo info =
                new FtpConnectionInfo(
                        "",
                        21,
                        "test",
                        "test-password",
                        "/test"
                );

        FtpClientFactory factory =
                new FtpClientFactory(info);

        assertThrows(
                IllegalArgumentException.class,
                factory::connect
        );
    }

    @Test
    void rejectMismatchedPort() {

        FtpConnectionInfo info =
                new FtpConnectionInfo(
                        "ftp://example.com:2121",
                        21,
                        "test",
                        "test-password",
                        "/test"
                );

        FtpClientFactory factory =
                new FtpClientFactory(info);

        assertThrows(
                IllegalArgumentException.class,
                factory::connect
        );
    }

    @Test
    void disconnectNullClientSafely() {

        FtpClientFactory factory =
                createFactory();

        assertDoesNotThrow(
                () -> factory.disconnect(null)
        );
    }

    @Test
    void disconnectUnconnectedClientSafely() {

        FtpClientFactory factory =
                createFactory();

        FTPClient client = new FTPClient();

        assertDoesNotThrow(
                () -> factory.disconnect(client)
        );
    }

    private FtpClientFactory createFactory() {

        return new FtpClientFactory(
                new FtpConnectionInfo(
                        "localhost",
                        21,
                        "test",
                        "test-password",
                        "/test"
                )
        );
    }
}