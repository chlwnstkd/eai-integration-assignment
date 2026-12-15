package com.example.eai.ftp;

import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPReply;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Objects;

public class FtpConnectionChecker {

    private static final Logger log =
            LoggerFactory.getLogger(
                    FtpConnectionChecker.class
            );

    private final FtpClientFactory clientFactory;

    public FtpConnectionChecker(
            FtpClientFactory clientFactory
    ) {

        this.clientFactory =
                Objects.requireNonNull(clientFactory);
    }

    public void check() throws IOException {

        FTPClient client = null;

        log.info("FTP connection check started.");

        try {

            // 1. FTP 연결 생성
            client = clientFactory.connect();

            // 2. 현재 디렉터리의 파일명 목록 조회
            String[] fileNames =
                    client.listNames();

            // 3. 목록 조회 성공 여부 확인
            if (fileNames == null
                    || !FTPReply.isPositiveCompletion(
                    client.getReplyCode()
            )) {

                throw new IOException(
                        "FTP file listing failed. ReplyCode: "
                                + client.getReplyCode()
                );
            }

            // 4. 파일명은 출력하지 않고 개수만 기록
            log.info(
                    "FTP file listing successful. Entry count: {}",
                    fileNames.length
            );

            log.info(
                    "FTP connection check completed."
            );

        } finally {

            clientFactory.disconnect(client);
        }
    }
}