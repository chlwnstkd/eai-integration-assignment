package com.example.eai.ftp;

import com.example.eai.model.FtpConnectionInfo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FtpFileUploaderTest {

    @TempDir
    Path tempDirectory;

    private final FtpClientFactory factory =
            new FtpClientFactory(
                    new FtpConnectionInfo(
                            "localhost",
                            21,
                            "test",
                            "test-password",
                            "/test"
                    )
            );

    private final FtpFileUploader uploader =
            new FtpFileUploader(factory);

    @Test
    void rejectNullFactory() {

        assertThrows(
                NullPointerException.class,
                () -> new FtpFileUploader(null)
        );
    }

    @Test
    void rejectNullFile() {

        assertThrows(
                IllegalArgumentException.class,
                () -> uploader.upload(null)
        );
    }

    @Test
    void rejectMissingFile() {

        Path file = tempDirectory.resolve(
                "홍길동_영수증_O001.txt"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> uploader.upload(file)
        );
    }

    @Test
    void rejectDirectory() {

        assertThrows(
                IllegalArgumentException.class,
                () -> uploader.upload(tempDirectory)
        );
    }

    @Test
    void rejectInvalidFileName()
            throws IOException {

        Path file = tempDirectory.resolve(
                "invalid.txt"
        );

        Files.writeString(file, "test");

        assertThrows(
                IllegalArgumentException.class,
                () -> uploader.upload(file)
        );
    }

    @Test
    void rejectEmptyReceipt()
            throws IOException {

        Path file = tempDirectory.resolve(
                "홍길동_영수증_O001.txt"
        );

        Files.createFile(file);

        assertThrows(
                IOException.class,
                () -> uploader.upload(file)
        );
    }
}