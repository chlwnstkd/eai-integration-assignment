package com.example.eai.service;

import com.example.eai.database.OracleConnectionFactory;
import com.example.eai.ftp.FtpClientFactory;
import com.example.eai.ftp.FtpFileUploader;
import com.example.eai.model.DatabaseConnectionInfo;
import com.example.eai.model.FtpConnectionInfo;
import com.example.eai.model.Order;
import com.example.eai.model.OrderStatus;
import com.example.eai.model.ReceiptProcessingResult;
import com.example.eai.model.ReceiptTransferHistory;
import com.example.eai.model.ReceiptTransferStatus;
import com.example.eai.receipt.ReceiptFileGenerator;
import com.example.eai.repository.OrderRepository;
import com.example.eai.repository.ReceiptHistoryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ReceiptRecoveryTest {

    @TempDir
    Path tempDirectory;

    @Test
    void recoverConfirmedTransferWithoutUploadingAgain()
            throws Exception {

        FakeOrderRepository orderRepository =
                new FakeOrderRepository();

        orderRepository.addOrder("O003");

        ReceiptHistoryRepository historyRepository =
                createHistoryRepository();

        confirmTransfer(
                historyRepository,
                "O003"
        );

        ReceiptService service =
                createService(
                        orderRepository,
                        historyRepository
                );

        ReceiptProcessingResult result =
                service.processPendingReceipts(1);

        assertEquals(1, result.successCount());

        assertEquals(0, result.failureCount());

        assertEquals(
                OrderStatus.RECEIPT_UPLOADED,
                orderRepository.findStatusById("O003")
                        .orElseThrow()
        );

        assertEquals(
                ReceiptTransferStatus.COMPLETED,
                historyRepository.findByOrderId("O003")
                        .orElseThrow()
                        .status()
        );

        assertFalse(
                Files.exists(
                        tempDirectory.resolve("receipts")
                )
        );
    }

    @Test
    void heldOrderDoesNotBlockOtherOrders()
            throws Exception {

        FakeOrderRepository orderRepository =
                new FakeOrderRepository();

        orderRepository.addOrder("O001");

        orderRepository.addOrder("O003");

        ReceiptHistoryRepository historyRepository =
                createHistoryRepository();

        historyRepository.holdLegacyOrder("O001");

        confirmTransfer(
                historyRepository,
                "O003"
        );

        ReceiptService service =
                createService(
                        orderRepository,
                        historyRepository
                );

        ReceiptProcessingResult result =
                service.processPendingReceipts(1);

        assertEquals(1, result.targetCount());

        assertEquals(1, result.successCount());

        assertEquals(
                OrderStatus.RECEIVED,
                orderRepository.findStatusById("O001")
                        .orElseThrow()
        );

        assertEquals(
                OrderStatus.RECEIPT_UPLOADED,
                orderRepository.findStatusById("O003")
                        .orElseThrow()
        );

        assertEquals(
                ReceiptTransferStatus.UNCERTAIN,
                historyRepository.findByOrderId("O001")
                        .orElseThrow()
                        .status()
        );
    }

    @Test
    void preserveConfirmedHistoryWhenStatusUpdateFails()
            throws Exception {

        FakeOrderRepository orderRepository =
                new FakeOrderRepository();

        orderRepository.addOrder("O003");

        ReceiptHistoryRepository historyRepository =
                createHistoryRepository();

        confirmTransfer(
                historyRepository,
                "O003"
        );

        ReceiptService service =
                createService(
                        orderRepository,
                        historyRepository
                );

        orderRepository.rejectUpdates = true;

        ReceiptProcessingResult first =
                service.processPendingReceipts(1);

        assertEquals(1, first.failureCount());

        assertEquals(
                ReceiptTransferStatus.CONFIRMED,
                historyRepository.findByOrderId("O003")
                        .orElseThrow()
                        .status()
        );

        orderRepository.rejectUpdates = false;

        ReceiptProcessingResult second =
                service.processPendingReceipts(1);

        assertEquals(1, second.successCount());

        assertEquals(
                OrderStatus.RECEIPT_UPLOADED,
                orderRepository.findStatusById("O003")
                        .orElseThrow()
        );

        assertEquals(
                ReceiptTransferStatus.COMPLETED,
                historyRepository.findByOrderId("O003")
                        .orElseThrow()
                        .status()
        );
    }

    private ReceiptHistoryRepository
    createHistoryRepository() {

        return new ReceiptHistoryRepository(
                tempDirectory.resolve("history"),
                "TEST_KEY"
        );
    }

    private void confirmTransfer(
            ReceiptHistoryRepository repository,
            String orderId
    ) throws Exception {

        repository.save(
                ReceiptTransferHistory.create(
                        orderId,
                        ReceiptTransferStatus.IN_PROGRESS,
                        "FTP_TRANSFER_STARTED"
                )
        );

        repository.save(
                ReceiptTransferHistory.create(
                        orderId,
                        ReceiptTransferStatus.CONFIRMED,
                        "FTP_UPLOAD_VERIFIED"
                )
        );
    }

    private ReceiptService createService(
            OrderRepository orderRepository,
            ReceiptHistoryRepository historyRepository
    ) {

        ReceiptFileGenerator fileGenerator =
                new ReceiptFileGenerator(
                        tempDirectory.resolve("receipts"),
                        "테스트"
                );

        FtpClientFactory ftpClientFactory =
                new FtpClientFactory(
                        new FtpConnectionInfo(
                                "https://invalid.invalid",
                                21,
                                "test",
                                "test",
                                "/"
                        )
                );

        FtpFileUploader uploader =
                new FtpFileUploader(
                        ftpClientFactory
                );

        return new ReceiptService(
                orderRepository,
                fileGenerator,
                uploader,
                historyRepository
        );
    }

    private static class FakeOrderRepository
            extends OrderRepository {

        private final Map<String, OrderStatus> statuses =
                new LinkedHashMap<>();

        private boolean rejectUpdates;

        FakeOrderRepository() {

            super(
                    new OracleConnectionFactory(
                            new DatabaseConnectionInfo(
                                    "jdbc:oracle:thin:@localhost:1521/XEPDB1",
                                    "test",
                                    "test",
                                    "ORDER_TB"
                            )
                    ) {

                        @Override
                        public Connection getConnection() {

                            throw new AssertionError(
                                    "Real DB access is not allowed."
                            );
                        }
                    },
                    "TEST_KEY"
            );
        }

        void addOrder(String orderId) {

            statuses.put(
                    orderId,
                    OrderStatus.RECEIVED
            );
        }

        @Override
        public List<Order> findByStatus(
                OrderStatus status
        ) {

            return statuses.entrySet()
                    .stream()
                    .filter(entry ->
                            entry.getValue() == status
                    )
                    .map(entry ->
                            new Order(
                                    entry.getKey(),
                                    "TEST_KEY",
                                    "U001",
                                    "I001",
                                    "테스트고객",
                                    "테스트주소",
                                    "테스트상품",
                                    "1000",
                                    entry.getValue()
                            )
                    )
                    .toList();
        }

        @Override
        public Optional<OrderStatus> findStatusById(
                String orderId
        ) {

            return Optional.ofNullable(
                    statuses.get(orderId)
            );
        }

        @Override
        public boolean updateStatus(
                String orderId,
                OrderStatus currentStatus,
                OrderStatus nextStatus
        ) {

            if (rejectUpdates
                    || statuses.get(orderId)
                    != currentStatus) {

                return false;
            }

            if (!currentStatus.canTransitionTo(nextStatus)) {

                throw new IllegalArgumentException(
                        "Invalid test transition."
                );
            }

            statuses.put(
                    orderId,
                    nextStatus
            );

            return true;
        }
    }
}