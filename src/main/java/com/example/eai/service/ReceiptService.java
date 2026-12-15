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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class ReceiptService {

    private static final Logger log =
            LoggerFactory.getLogger(
                    ReceiptService.class
            );

    private final OrderRepository orderRepository;

    private final ReceiptFileGenerator fileGenerator;

    private final FtpFileUploader ftpFileUploader;

    private final OrderStatusService orderStatusService;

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

                Path receiptFile =
                        fileGenerator.generate(order);

                log.info(
                        "Receipt file ready. OrderId: {}",
                        order.orderId()
                );

                stage = "FTP_UPLOAD";

                FtpUploadResult uploadResult =
                        ftpFileUploader.upload(
                                receiptFile
                        );

                if (uploadResult
                        == FtpUploadResult.ALREADY_EXISTS) {

                    skippedCount++;

                    log.warn(
                            "Receipt upload skipped. OrderId: {}, Reason: FILE_ALREADY_EXISTS",
                            order.orderId()
                    );

                    continue;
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

    private List<Order> findPendingOrders()
            throws SQLException {

        Map<String, Order> orders =
                new LinkedHashMap<>();

        for (Order order :
                orderRepository.findByStatus(
                        OrderStatus.RECEIVED
                )) {

            orders.put(order.orderId(), order);
        }

        for (Order order :
                orderRepository.findByStatus(
                        OrderStatus.SHIPMENT_SAVED
                )) {

            orders.put(order.orderId(), order);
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