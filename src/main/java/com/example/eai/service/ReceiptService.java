package com.example.eai.service;

import com.example.eai.ftp.FtpFileUploader;
import com.example.eai.model.FtpUploadResult;
import com.example.eai.model.Order;
import com.example.eai.model.OrderStatus;
import com.example.eai.model.ReceiptProcessingResult;
import com.example.eai.receipt.ReceiptFileGenerator;
import com.example.eai.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;

public class ReceiptService {

    private static final Logger log =
            LoggerFactory.getLogger(
                    ReceiptService.class
            );

    private final OrderRepository orderRepository;

    private final ReceiptFileGenerator fileGenerator;

    private final FtpFileUploader ftpFileUploader;

    public ReceiptService(
            OrderRepository orderRepository,
            ReceiptFileGenerator fileGenerator,
            FtpFileUploader ftpFileUploader
    ) {

        this.orderRepository =
                Objects.requireNonNull(orderRepository);

        this.fileGenerator =
                Objects.requireNonNull(fileGenerator);

        this.ftpFileUploader =
                Objects.requireNonNull(ftpFileUploader);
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
                orderRepository.findByStatus(
                        OrderStatus.RECEIVED
                );

        List<Order> orders =
                pendingOrders.stream()
                        .limit(maxCount)
                        .toList();

        log.info(
                "Receipt processing started. Pending: {}, Target: {}",
                pendingOrders.size(),
                orders.size()
        );

        int successCount = 0;
        int failureCount = 0;
        int skippedCount = 0;

        for (Order order : orders) {

            String stage = "FILE_GENERATION";

            try {

                // 1. 로컬 영수증 파일 생성
                Path receiptFile =
                        fileGenerator.generate(order);

                log.info(
                        "Receipt file ready. OrderId: {}",
                        order.orderId()
                );

                // 2. FTP 업로드
                stage = "FTP_UPLOAD";

                FtpUploadResult uploadResult =
                        ftpFileUploader.upload(
                                receiptFile
                        );

                // 기존 파일은 임의로 성공 처리하지 않음
                if (uploadResult
                        == FtpUploadResult.ALREADY_EXISTS) {

                    skippedCount++;

                    log.warn(
                            "Receipt upload skipped. OrderId: {}, Reason: FILE_ALREADY_EXISTS",
                            order.orderId()
                    );

                    continue;
                }

                // 3. 주문 상태 변경
                stage = "STATUS_UPDATE";

                boolean updated =
                        orderRepository.updateStatus(
                                order.orderId(),
                                OrderStatus.RECEIVED,
                                OrderStatus.RECEIPT_UPLOADED
                        );

                if (!updated) {

                    failureCount++;

                    log.error(
                            "Receipt status update not confirmed. OrderId: {}",
                            order.orderId()
                    );

                    break;
                }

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

                break;

            } catch (IOException | RuntimeException e) {

                failureCount++;

                log.error(
                        "Receipt processing failed. OrderId: {}, Stage: {}, Type: {}",
                        order.orderId(),
                        stage,
                        e.getClass().getSimpleName()
                );

                if (!"FILE_GENERATION".equals(stage)) {

                    break;
                }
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
                "Receipt processing completed. Target: {}, Success: {}, Failure: {}, Skipped: {}, NotProcessed: {}",
                result.targetCount(),
                result.successCount(),
                result.failureCount(),
                result.skippedCount(),
                result.notProcessedCount()
        );

        return result;
    }
}