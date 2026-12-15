package com.example.eai.ftp;

import com.example.eai.model.FtpUploadResult;
import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPFile;
import org.apache.commons.net.ftp.FTPReply;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

public class FtpFileUploader {

    private static final Logger log =
            LoggerFactory.getLogger(
                    FtpFileUploader.class
            );

    private final FtpClientFactory clientFactory;

    public FtpFileUploader(
            FtpClientFactory clientFactory
    ) {

        this.clientFactory =
                Objects.requireNonNull(clientFactory);
    }

    public synchronized FtpUploadResult upload(
            Path file
    ) throws IOException {

        // 1. 로컬 파일 검증
        if (file == null || !Files.isRegularFile(file)) {

            throw new IllegalArgumentException(
                    "Valid receipt file is required."
            );
        }

        String fileName =
                file.getFileName().toString();

        if (!fileName.matches(
                "[가-힣]+_영수증_[A-Z][0-9]{3}\\.txt"
        )) {

            throw new IllegalArgumentException(
                    "Invalid receipt file name."
            );
        }

        long localFileSize = Files.size(file);

        if (localFileSize == 0) {

            throw new IOException(
                    "Receipt file is empty."
            );
        }

        // 2. 서버의 덮어쓰기 방지 정책 확인
        if (!"true".equalsIgnoreCase(
                System.getenv("EAI_FTP_NO_OVERWRITE_CONFIRMED")
        )) {

            throw new IOException(
                    "FTP no-overwrite policy is not confirmed."
            );
        }

        FTPClient client = null;

        try {

            // 3. FTP 서버 연결
            client = clientFactory.connect();

            // 4. 기존 파일 목록 확인
            Set<String> before =
                    readRemoteFileNames(client);

            log.info(
                    "FTP pre-upload listing completed. Count: {}",
                    before.size()
            );

            if (before.contains(fileName)) {

                log.warn(
                        "Receipt already exists on FTP server."
                );

                return FtpUploadResult.ALREADY_EXISTS;
            }

            // 5. 지정한 파일명으로 신규 업로드
            try (InputStream input =
                         Files.newInputStream(file)) {

                boolean uploaded =
                        client.storeFile(
                                fileName,
                                input
                        );

                log.info(
                        "FTP STOR result: {}, ReplyCode: {}",
                        uploaded,
                        client.getReplyCode()
                );

                if (!uploaded
                        || !FTPReply.isPositiveCompletion(
                        client.getReplyCode()
                )) {

                    throw new IOException(
                            "FTP upload failed. ReplyCode: "
                                    + client.getReplyCode()
                    );
                }
            }

            // 6. 업로드 이후 파일명 확인
            Set<String> after =
                    readRemoteFileNames(client);

            boolean exists =
                    after.contains(fileName);

            log.info(
                    "FTP post-upload verification. ExpectedFileExists: {}",
                    exists
            );

            if (!exists) {

                throw new IOException(
                        "Uploaded receipt file name not confirmed."
                );
            }

            // 7. 원격 파일 크기 확인
            FTPFile[] remoteFiles =
                    client.listFiles(fileName);

            if (remoteFiles == null
                    || !FTPReply.isPositiveCompletion(
                    client.getReplyCode()
            )) {

                throw new IOException(
                        "FTP file metadata query failed."
                );
            }

            boolean sizeMatched = false;

            for (FTPFile remoteFile : remoteFiles) {

                if (remoteFile != null
                        && remoteFile.isFile()
                        && fileName.equals(
                        remoteFile.getName()
                )
                        && remoteFile.getSize()
                        == localFileSize) {

                    sizeMatched = true;
                    break;
                }
            }

            log.info(
                    "FTP file size verification. LocalBytes: {}, Matched: {}",
                    localFileSize,
                    sizeMatched
            );

            if (!sizeMatched) {

                throw new IOException(
                        "FTP uploaded file size not confirmed."
                );
            }

            log.info(
                    "New FTP receipt upload confirmed."
            );

            return FtpUploadResult.UPLOADED;

        } finally {

            clientFactory.disconnect(client);
        }
    }

    private Set<String> readRemoteFileNames(
            FTPClient client
    ) throws IOException {

        String[] names = client.listNames();

        if (names == null
                || !FTPReply.isPositiveCompletion(
                client.getReplyCode()
        )) {

            throw new IOException(
                    "FTP file listing failed. ReplyCode: "
                            + client.getReplyCode()
            );
        }

        return new HashSet<>(
                Arrays.asList(names)
        );
    }
}