package com.example.eai.receipt;

import com.example.eai.model.Order;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

public class ReceiptFileGenerator {

    private final Path outputDirectory;

    private final String applicantName;

    public ReceiptFileGenerator(
            Path outputDirectory,
            String applicantName
    ) {

        if (outputDirectory == null) {

            throw new IllegalArgumentException(
                    "Output directory is required."
            );
        }

        if (applicantName == null
                || !applicantName.matches("[가-힣]+")) {

            throw new IllegalArgumentException(
                    "Korean applicant name is required."
            );
        }

        this.outputDirectory = outputDirectory;
        this.applicantName = applicantName;
    }

    public Path generate(Order order)
            throws IOException {

        if (order == null
                || order.orderId() == null
                || !order.orderId().matches("[A-Z][0-9]{3}")) {

            throw new IllegalArgumentException(
                    "Valid order is required."
            );
        }

        Files.createDirectories(outputDirectory);

        String fileName = applicantName
                + "_영수증_"
                + order.orderId()
                + ".txt";

        Path filePath =
                outputDirectory.resolve(fileName);

        String content =
                createReceiptContent(order);

        if (Files.exists(filePath)) {

            String existingContent =
                    Files.readString(
                            filePath,
                            StandardCharsets.UTF_8
                    );

            if (!content.equals(existingContent)) {

                throw new IOException(
                        "Existing receipt content mismatch."
                );
            }

            return filePath;
        }

        Files.writeString(
                filePath,
                content,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE_NEW
        );

        return filePath;
    }

    private String createReceiptContent(Order order) {

        return """
                ========================================
                              주문 영수증
                ========================================
                주문번호: %s
                고객번호: %s
                고객명: %s
                배송주소: %s
                상품번호: %s
                상품명: %s
                결제금액: %s
                ========================================
                """.formatted(
                order.orderId(),
                order.userId(),
                order.name(),
                order.address(),
                order.itemId(),
                order.itemName(),
                order.price()
        );
    }
}