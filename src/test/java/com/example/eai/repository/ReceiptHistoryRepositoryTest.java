package com.example.eai.repository;

import com.example.eai.model.ReceiptTransferHistory;
import com.example.eai.model.ReceiptTransferStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ReceiptHistoryRepositoryTest {

    @TempDir
    Path tempDirectory;

    @Test
    void returnEmptyWhenHistoryDoesNotExist()
            throws Exception {

        ReceiptHistoryRepository repository =
                createRepository();

        assertTrue(
                repository.findByOrderId("O001")
                        .isEmpty()
        );
    }

    @Test
    void preserveHistoryAfterRepositoryRecreation()
            throws Exception {

        ReceiptHistoryRepository repository =
                createRepository();

        repository.save(
                ReceiptTransferHistory.create(
                        "O001",
                        ReceiptTransferStatus.IN_PROGRESS,
                        "FTP_TRANSFER_STARTED"
                )
        );

        repository.save(
                ReceiptTransferHistory.create(
                        "O001",
                        ReceiptTransferStatus.CONFIRMED,
                        "FTP_UPLOAD_VERIFIED"
                )
        );

        ReceiptHistoryRepository recreated =
                createRepository();

        assertEquals(
                ReceiptTransferStatus.CONFIRMED,
                recreated.findByOrderId("O001")
                        .orElseThrow()
                        .status()
        );
    }

    @Test
    void isolateHistoryByApplicant()
            throws Exception {

        ReceiptHistoryRepository first =
                createRepository();

        first.holdLegacyOrder("O001");

        ReceiptHistoryRepository second =
                new ReceiptHistoryRepository(
                        tempDirectory,
                        "OTHER_TEST_KEY"
                );

        assertTrue(
                second.findByOrderId("O001")
                        .isEmpty()
        );
    }

    @Test
    void holdLegacyOrderWithoutChangingExistingHistory()
            throws Exception {

        ReceiptHistoryRepository repository =
                createRepository();

        repository.holdLegacyOrder("O001");

        ReceiptTransferHistory first =
                repository.findByOrderId("O001")
                        .orElseThrow();

        repository.holdLegacyOrder("O001");

        ReceiptTransferHistory second =
                repository.findByOrderId("O001")
                        .orElseThrow();

        assertEquals(
                ReceiptTransferStatus.UNCERTAIN,
                first.status()
        );

        assertEquals(
                "LEGACY_TRANSFER_UNVERIFIED",
                first.reasonCode()
        );

        assertEquals(first, second);
    }

    @Test
    void rejectAutomaticRetryOfUncertainTransfer()
            throws Exception {

        ReceiptHistoryRepository repository =
                createRepository();

        repository.holdLegacyOrder("O001");

        assertThrows(
                IllegalStateException.class,
                () -> repository.save(
                        ReceiptTransferHistory.create(
                                "O001",
                                ReceiptTransferStatus.IN_PROGRESS,
                                "FTP_TRANSFER_STARTED"
                        )
                )
        );

        assertEquals(
                ReceiptTransferStatus.UNCERTAIN,
                repository.findByOrderId("O001")
                        .orElseThrow()
                        .status()
        );
    }

    @Test
    void rejectCorruptedHistory()
            throws Exception {

        ReceiptHistoryRepository repository =
                createRepository();

        repository.holdLegacyOrder("O001");

        Path historyFile;

        try (var paths =
                     Files.walk(tempDirectory)) {

            historyFile =
                    paths.filter(path ->
                                    path.getFileName()
                                            .toString()
                                            .equals("O001.json")
                            )
                            .findFirst()
                            .orElseThrow();
        }

        Files.writeString(
                historyFile,
                "INVALID_JSON"
        );

        assertThrows(
                IOException.class,
                () -> repository.findByOrderId(
                        "O001"
                )
        );
    }

    @Test
    void rejectInvalidOrderId() {

        ReceiptHistoryRepository repository =
                createRepository();

        assertThrows(
                IllegalArgumentException.class,
                () -> repository.findByOrderId(
                        "../invalid"
                )
        );
    }

    private ReceiptHistoryRepository
    createRepository() {

        return new ReceiptHistoryRepository(
                tempDirectory,
                "TEST_KEY"
        );
    }
}