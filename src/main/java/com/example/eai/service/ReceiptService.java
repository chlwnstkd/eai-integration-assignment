package com.example.eai.service;

import com.example.eai.ftp.FtpFileUploader;
import com.example.eai.model.FtpUploadResult;
import com.example.eai.model.Order;
import com.example.eai.model.OrderStatus;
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

    public synchronized void processPendingReceipts(
            int maxCount
    ) throws SQLException {

        if (maxCount < 1) {

            throw new IllegalArgumentException(
                    "Positive receipt limit is required."
            );
        }

        // 1. 영수증 전송 대기 주문 조회
        List<Order> pendingOrders =
                orderRepository.findByStatus(
                        OrderStatus.RECEIVED
                );

        // 2. 이번 실행에서 처리할 주문 제한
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

                // 3. 영수증 파일 생성 또는 재사용
                Path receiptFile =
                        fileGenerator.generate(order);

                log.info(
                        "Receipt file ready. OrderId: {}",
                        order.orderId()
                );

                // 4. FTP 신규 업로드
                stage = "FTP_UPLOAD";

                FtpUploadResult uploadResult =
                        ftpFileUploader.upload(
                                receiptFile
                        );

                if (uploadResult
                        == FtpUploadResult.ALREADY_EXISTS) {

                    skippedCount++;

                    log.warn(
                            "Receipt upload skipped. OrderId: {}, Reason: ALREADY_EXISTS",
                            order.orderId()
                    );

                    continue;
                }

                // 5. FTP 성공 이후 DB 상태 변경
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
                            "Receipt uploaded but status update not confirmed. OrderId: {}",
                            order.orderId()
                    );

                    break;
                }

                successCount++;

                log.info(
                        "Receipt processing successful. OrderId: {}",
                        order.orderId()
                );

            } catch (IOException |
                     SQLException |
                     RuntimeException e) {

                failureCount++;

                log.error(
                        "Receipt processing failed. OrderId: {}, Stage: {}, Type: {}",
                        order.orderId(),
                        stage,
                        e.getClass().getSimpleName()
                );

                if (e instanceof IOException) {

                    log.error(
                            "Receipt I/O failure detail: {}",
                            e.getMessage()
                    );
                }

                // 외부 시스템의 결과가 불확실하면
                // 추가 전송을 중단한다.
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

        log.info(
                "Receipt processing completed. Target: {}, Success: {}, Failure: {}, Skipped: {}, NotProcessed: {}",
                orders.size(),
                successCount,
                failureCount,
                skippedCount,
                notProcessedCount
        );
    }
}