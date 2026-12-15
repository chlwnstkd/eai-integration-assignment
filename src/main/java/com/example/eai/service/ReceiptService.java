package com.example.eai.service;

import com.example.eai.ftp.FtpFileUploader;
import com.example.eai.model.FtpUploadResult;
import com.example.eai.model.Order;
import com.example.eai.model.OrderStatus;
import com.example.eai.model.ReceiptProcessingResult;
import com.example.eai.model.ReceiptTransferHistory;
import com.example.eai.model.ReceiptTransferStatus;
import com.example.eai.receipt.ReceiptFileGenerator;
import com.example.eai.repository.OrderRepository;
import com.example.eai.repository.ReceiptHistoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class ReceiptService {

    private static final Logger log =
            LoggerFactory.getLogger(
                    ReceiptService.class
            );

    private final OrderRepository orderRepository;

    private final ReceiptFileGenerator fileGenerator;

    private final FtpFileUploader ftpFileUploader;

    private final ReceiptHistoryRepository historyRepository;

    private final OrderStatusService orderStatusService;

    public ReceiptService(
            OrderRepository orderRepository,
            ReceiptFileGenerator fileGenerator,
            FtpFileUploader ftpFileUploader,
            ReceiptHistoryRepository historyRepository
    ) {

        this.orderRepository =
                Objects.requireNonNull(orderRepository);

        this.fileGenerator =
                Objects.requireNonNull(fileGenerator);

        this.ftpFileUploader =
                Objects.requireNonNull(ftpFileUploader);

        this.historyRepository =
                Objects.requireNonNull(historyRepository);

        this.orderStatusService =
                new OrderStatusService(orderRepository);
    }

    public synchronized ReceiptProcessingResult
    processPendingReceipts(int maxCount)
            throws SQLException {

        if (maxCount < 1) {

            throw new IllegalArgumentException(
                    "Positive receipt limit is required."
            );
        }

        List<Order> pendingOrders =
                findPendingOrders();

        List<Order> eligibleOrders =
                new ArrayList<>();

        int heldCount = 0;

        for (Order order : pendingOrders) {

            try {

                Optional<ReceiptTransferHistory> history =
                        historyRepository.findByOrderId(
                                order.orderId()
                        );

                if (history.isPresent()
                        && history.get()
                        .status()
                        .requiresReview()) {

                    heldCount++;

                    log.warn(
                            "Receipt transfer held. OrderId: {}, TransferStatus: {}, Reason: {}",
                            order.orderId(),
                            history.get().status(),
                            history.get().reasonCode()
                    );

                    continue;
                }

                eligibleOrders.add(order);

            } catch (IOException | RuntimeException e) {

                heldCount++;

                log.error(
                        "Receipt history unavailable. OrderId: {}, Type: {}",
                        order.orderId(),
                        e.getClass().getSimpleName()
                );
            }
        }

        List<Order> orders =
                eligibleOrders.stream()
                        .limit(maxCount)
                        .toList();

        log.info(
                "Receipt processing started. Pending: {}, Held: {}, Target: {}",
                pendingOrders.size(),
                heldCount,
                orders.size()
        );

        int successCount = 0;
        int failureCount = 0;
        int skippedCount = 0;

        for (Order order : orders) {

            String stage = "HISTORY_READ";

            try {

                Optional<ReceiptTransferHistory> history =
                        historyRepository.findByOrderId(
                                order.orderId()
                        );

                if (history.isPresent()
                        && history.get()
                        .status()
                        .requiresReview()) {

                    skippedCount++;

                    continue;
                }

                boolean transferConfirmed =
                        history.isPresent()
                                && history.get()
                                .status()
                                .isTransferConfirmed();

                if (transferConfirmed) {

                    log.info(
                            "Confirmed receipt transfer reused. OrderId: {}",
                            order.orderId()
                    );

                } else {

                    stage = "FILE_GENERATION";

                    Path receiptFile =
                            fileGenerator.generate(order);

                    stage = "HISTORY_PREPARE";

                    saveHistory(
                            order.orderId(),
                            ReceiptTransferStatus.IN_PROGRESS,
                            "FTP_TRANSFER_STARTED"
                    );

                    stage = "FTP_UPLOAD";

                    try {

                        FtpUploadResult uploadResult =
                                ftpFileUploader.upload(
                                        receiptFile
                                );

                        if (uploadResult
                                == FtpUploadResult.ALREADY_EXISTS) {

                            saveHistory(
                                    order.orderId(),
                                    ReceiptTransferStatus.UNCERTAIN,
                                    "REMOTE_FILE_ALREADY_EXISTS"
                            );

                            skippedCount++;

                            log.warn(
                                    "Receipt transfer requires review. OrderId: {}",
                                    order.orderId()
                            );

                            continue;
                        }

                        if (uploadResult
                                != FtpUploadResult.UPLOADED) {

                            throw new IOException(
                                    "Unexpected FTP upload result."
                            );
                        }

                        stage = "HISTORY_CONFIRM";

                        saveHistory(
                                order.orderId(),
                                ReceiptTransferStatus.CONFIRMED,
                                "FTP_UPLOAD_VERIFIED"
                        );

                    } catch (IOException | RuntimeException e) {

                        markUncertainSafely(
                                order.orderId(),
                                e
                        );

                        throw e;
                    }
                }

                stage = "STATUS_UPDATE";

                boolean updated =
                        orderStatusService.completeReceipt(
                                order.orderId(),
                                order.status()
                        );

                if (!updated) {

                    failureCount++;

                    log.error(
                            "Receipt status update not confirmed. OrderId: {}",
                            order.orderId()
                    );

                    continue;
                }

                stage = "HISTORY_COMPLETE";

                saveHistory(
                        order.orderId(),
                        ReceiptTransferStatus.COMPLETED,
                        "ORDER_STATUS_UPDATED"
                );

                successCount++;

                log.info(
                        "Receipt processing successful. OrderId: {}",
                        order.orderId()
                );

            } catch (SQLException e) {

                failureCount++;

                log.error(
                        "Receipt database failure. OrderId: {}, Stage: {}, SQLState: {}, ErrorCode: {}",
                        order.orderId(),
                        stage,
                        e.getSQLState(),
                        e.getErrorCode()
                );

            } catch (IOException | RuntimeException e) {

                failureCount++;

                log.error(
                        "Receipt processing failed. OrderId: {}, Stage: {}, Type: {}",
                        order.orderId(),
                        stage,
                        e.getClass().getSimpleName()
                );
            }
        }

        int notProcessedCount =
                orders.size()
                        - successCount
                        - failureCount
                        - skippedCount;

        ReceiptProcessingResult result =
                new ReceiptProcessingResult(
                        orders.size(),
                        successCount,
                        failureCount,
                        skippedCount,
                        notProcessedCount
                );

        log.info(
                "Receipt processing completed. Target: {}, Success: {}, Failure: {}, Skipped: {}, NotProcessed: {}, Held: {}",
                result.targetCount(),
                result.successCount(),
                result.failureCount(),
                result.skippedCount(),
                result.notProcessedCount(),
                heldCount
        );

        return result;
    }

    private void saveHistory(
            String orderId,
            ReceiptTransferStatus status,
            String reasonCode
    ) throws IOException {

        historyRepository.save(
                ReceiptTransferHistory.create(
                        orderId,
                        status,
                        reasonCode
                )
        );
    }

    private void markUncertainSafely(
            String orderId,
            Exception originalError
    ) {

        try {

            Optional<ReceiptTransferHistory> history =
                    historyRepository.findByOrderId(
                            orderId
                    );

            if (history.isPresent()
                    && history.get().status()
                    == ReceiptTransferStatus.IN_PROGRESS) {

                saveHistory(
                        orderId,
                        ReceiptTransferStatus.UNCERTAIN,
                        "FTP_RESULT_UNVERIFIED"
                );
            }

        } catch (IOException | RuntimeException e) {

            originalError.addSuppressed(e);

            log.error(
                    "Receipt uncertainty history update failed. OrderId: {}",
                    orderId
            );
        }
    }

    private List<Order> findPendingOrders()
            throws SQLException {

        Map<String, Order> orders =
                new LinkedHashMap<>();

        for (Order order :
                orderRepository.findByStatus(
                        OrderStatus.RECEIVED
                )) {

            orders.put(
                    order.orderId(),
                    order
            );
        }

        for (Order order :
                orderRepository.findByStatus(
                        OrderStatus.SHIPMENT_SAVED
                )) {

            orders.put(
                    order.orderId(),
                    order
            );
        }

        return orders.values()
                .stream()
                .sorted(
                        Comparator.comparing(
                                Order::orderId
                        )
                )
                .toList();
    }
}