package com.example.eai.ftp;

import com.example.eai.model.FtpConnectionInfo;
import org.apache.commons.net.ftp.FTP;
import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPReply;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;

public class FtpClientFactory {

    private static final Logger log =
            LoggerFactory.getLogger(
                    FtpClientFactory.class
            );

    private static final int CONNECT_TIMEOUT = 10000;
    private static final int READ_TIMEOUT = 30000;

    private final FtpConnectionInfo connectionInfo;

    public FtpClientFactory(
            FtpConnectionInfo connectionInfo
    ) {

        if (connectionInfo == null) {

            throw new IllegalArgumentException(
                    "FTP connection info is required."
            );
        }

        this.connectionInfo = connectionInfo;
    }

    public FTPClient connect() throws IOException {

        FTPClient client = new FTPClient();

        client.setConnectTimeout(CONNECT_TIMEOUT);
        client.setDefaultTimeout(READ_TIMEOUT);

        client.setDataTimeout(
                Duration.ofSeconds(30)
        );

        client.setControlEncoding("UTF-8");

        String host = resolveHost(
                connectionInfo.url()
        );

        try {

            // 1. FTP 서버 연결
            client.connect(
                    host,
                    connectionInfo.port()
            );

            client.setSoTimeout(READ_TIMEOUT);

            // 2. 서버 연결 응답 확인
            if (!FTPReply.isPositiveCompletion(
                    client.getReplyCode()
            )) {

                throw new IOException(
                        "FTP server rejected connection. ReplyCode: "
                                + client.getReplyCode()
                );
            }

            log.info("FTP server connected.");

            // 3. FTP 로그인
            boolean loggedIn = client.login(
                    connectionInfo.id(),
                    connectionInfo.password()
            );

            if (!loggedIn) {

                throw new IOException(
                        "FTP login failed. ReplyCode: "
                                + client.getReplyCode()
                );
            }

            log.info("FTP login successful.");

            // 4. Passive Mode 설정
            client.enterLocalPassiveMode();

            // 5. Binary Mode 설정
            if (!client.setFileType(
                    FTP.BINARY_FILE_TYPE
            )) {

                throw new IOException(
                        "FTP binary mode configuration failed."
                );
            }

            // 6. 제공된 작업 디렉터리 이동
            if (!client.changeWorkingDirectory(
                    connectionInfo.path()
            )) {

                throw new IOException(
                        "FTP working directory change failed. ReplyCode: "
                                + client.getReplyCode()
                );
            }

            log.info("FTP working directory ready.");

            return client;

        } catch (IOException | RuntimeException e) {

            disconnect(client);

            throw e;
        }
    }

    public void disconnect(FTPClient client) {

        if (client == null || !client.isConnected()) {
            return;
        }

        try {

            client.logout();

        } catch (IOException e) {

            log.warn("FTP logout failed.");

        } finally {

            try {

                client.disconnect();

                log.info("FTP connection closed.");

            } catch (IOException e) {

                log.warn("FTP disconnect failed.");
            }
        }
    }

    private String resolveHost(String url) {

        if (url == null || url.isBlank()) {

            throw new IllegalArgumentException(
                    "FTP host is required."
            );
        }

        if (url.contains("://")) {

            URI uri = URI.create(url);

            if (!"ftp".equalsIgnoreCase(uri.getScheme())
                    || uri.getHost() == null
                    || uri.getUserInfo() != null) {

                throw new IllegalArgumentException(
                        "Invalid FTP URL."
                );
            }

            if (uri.getPort() != -1
                    && uri.getPort() != connectionInfo.port()) {

                throw new IllegalArgumentException(
                        "FTP port mismatch."
                );
            }

            return uri.getHost();
        }

        return url;
    }
}