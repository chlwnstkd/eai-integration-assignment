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
import com.example.eai.monitoring.IntegrationErrorHistory;
import com.example.eai.monitoring.IntegrationType;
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

    private final IntegrationErrorHistory errorHistory;

    public ReceiptService(
            OrderRepository orderRepository,
            ReceiptFileGenerator fileGenerator,
            FtpFileUploader ftpFileUploader,
            ReceiptHistoryRepository historyRepository
    ) {

        this(
                orderRepository,
                fileGenerator,
                ftpFileUploader,
                historyRepository,
                new IntegrationErrorHistory()
        );
    }

    public ReceiptService(
            OrderRepository orderRepository,
            ReceiptFileGenerator fileGenerator,
            FtpFileUploader ftpFileUploader,
            ReceiptHistoryRepository historyRepository,
            IntegrationErrorHistory errorHistory
    ) {

        this.orderRepository =
                Objects.requireNonNull(orderRepository);

        this.fileGenerator =
                Objects.requireNonNull(fileGenerator);

        this.ftpFileUploader =
                Objects.requireNonNull(ftpFileUploader);

        this.historyRepository =
                Objects.requireNonNull(historyRepository);

        this.errorHistory =
                Objects.requireNonNull(errorHistory);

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

        // 1. 처리 보류 주문을 배치 대상에서 제외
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

                recordError(
                        order.orderId(),
                        "HISTORY_READ",
                        "HISTORY_UNAVAILABLE"
                );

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

        // 2. 영수증 업무 처리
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

                // 3. 이미 FTP 전송이 확인된 주문
                if (transferConfirmed) {

                    log.info(
                            "Confirmed receipt transfer reused. OrderId: {}",
                            order.orderId()
                    );

                } else {

                    // 4. 신규 영수증 파일 생성
                    stage = "FILE_GENERATION";

                    Path receiptFile =
                            fileGenerator.generate(order);

                    // 5. FTP 전송 시작 이력 저장
                    stage = "HISTORY_PREPARE";

                    saveHistory(
                            order.orderId(),
                            ReceiptTransferStatus.IN_PROGRESS,
                            "FTP_TRANSFER_STARTED"
                    );

                    stage = "FTP_UPLOAD";

                    try {

                        // 6. FTP 신규 파일 업로드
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

                        // 7. FTP 전송 성공 이력 저장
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

                // 8. 주문 DB 회계 완료 상태 반영
                stage = "STATUS_UPDATE";

                boolean updated =
                        orderStatusService.completeReceipt(
                                order.orderId(),
                                order.status()
                        );

                if (!updated) {

                    failureCount++;

                    recordError(
                            order.orderId(),
                            stage,
                            "STATUS_UPDATE_NOT_CONFIRMED"
                    );

                    log.error(
                            "Receipt status update not confirmed. OrderId: {}",
                            order.orderId()
                    );

                    continue;
                }

                // 9. 최종 전송 이력 완료 처리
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

                recordError(
                        order.orderId(),
                        stage,
                        "DATABASE_ERROR"
                );

                log.error(
                        "Receipt database failure. OrderId: {}, Stage: {}, SQLState: {}, ErrorCode: {}",
                        order.orderId(),
                        stage,
                        e.getSQLState(),
                        e.getErrorCode()
                );

            } catch (IOException | RuntimeException e) {

                failureCount++;

                recordError(
                        order.orderId(),
                        stage,
                        e instanceof IOException
                                ? "IO_ERROR"
                                : "PROCESSING_ERROR"
                );

                log.error(
                        "Receipt processing failed. OrderId: {}, Stage: {}, Type: {}",
                        order.orderId(),
                        stage,
                        e.getClass().getSimpleName()
                );
            }
        }

        // 10. 배치 처리 결과 집계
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

    // FTP 전송 이력 저장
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

    // 불확실한 전송 결과를 안전하게 기록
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

    // 영수증 처리 대상 주문 조회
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

    // 모니터링을 위한 개별 주문 오류 기록
    private void recordError(
            String orderId,
            String stage,
            String errorCode
    ) {

        errorHistory.record(
                orderId,
                IntegrationType.RECEIPT,
                stage,
                errorCode
        );
    }
}