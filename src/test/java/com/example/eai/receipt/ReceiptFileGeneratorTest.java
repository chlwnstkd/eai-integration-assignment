package com.example.eai.receipt;

import com.example.eai.model.Order;
import com.example.eai.model.OrderStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ReceiptFileGeneratorTest {

    @TempDir
    Path tempDirectory;

    private final Order order = new Order(
            "O001",
            "TEST_KEY",
            "U001",
            "I001",
            "테스트고객",
            "테스트 주소",
            "노트북",
            "10000",
            OrderStatus.RECEIVED
    );

    @Test
    void generateReceiptFile() throws IOException {

        ReceiptFileGenerator generator =
                new ReceiptFileGenerator(
                        tempDirectory,
                        "홍길동"
                );

        Path file = generator.generate(order);

        assertTrue(Files.exists(file));

        assertEquals(
                "홍길동_영수증_O001.txt",
                file.getFileName().toString()
        );
    }

    @Test
    void writeCorrectReceiptContent()
            throws IOException {

        ReceiptFileGenerator generator =
                new ReceiptFileGenerator(
                        tempDirectory,
                        "홍길동"
                );

        Path file = generator.generate(order);

        String content = Files.readString(
                file,
                StandardCharsets.UTF_8
        );

        assertTrue(content.contains("주문번호: O001"));
        assertTrue(content.contains("고객번호: U001"));
        assertTrue(content.contains("고객명: 테스트고객"));
        assertTrue(content.contains("배송주소: 테스트 주소"));
        assertTrue(content.contains("상품번호: I001"));
        assertTrue(content.contains("상품명: 노트북"));
        assertTrue(content.contains("결제금액: 10000"));

        assertFalse(content.contains("TEST_KEY"));
    }

    @Test
    void reuseExistingIdenticalReceipt()
            throws IOException {

        ReceiptFileGenerator generator =
                new ReceiptFileGenerator(
                        tempDirectory,
                        "홍길동"
                );

        Path first = generator.generate(order);

        Path second = generator.generate(order);

        assertEquals(first, second);

        try (var files = Files.list(tempDirectory)) {

            assertEquals(1, files.count());
        }
    }

    @Test
    void rejectExistingDifferentContent()
            throws IOException {

        Path existingFile = tempDirectory.resolve(
                "홍길동_영수증_O001.txt"
        );

        Files.writeString(
                existingFile,
                "Existing content",
                StandardCharsets.UTF_8
        );

        ReceiptFileGenerator generator =
                new ReceiptFileGenerator(
                        tempDirectory,
                        "홍길동"
                );

        assertThrows(
                IOException.class,
                () -> generator.generate(order)
        );

        assertEquals(
                "Existing content",
                Files.readString(
                        existingFile,
                        StandardCharsets.UTF_8
                )
        );
    }

    @Test
    void rejectInvalidApplicantName() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ReceiptFileGenerator(
                        tempDirectory,
                        "../invalid"
                )
        );
    }

    @Test
    void rejectNullOrder() {

        ReceiptFileGenerator generator =
                new ReceiptFileGenerator(
                        tempDirectory,
                        "홍길동"
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> generator.generate(null)
        );
    }

    @Test
    void createOutputDirectory()
            throws IOException {

        Path output = tempDirectory.resolve(
                "receipts"
        );

        ReceiptFileGenerator generator =
                new ReceiptFileGenerator(
                        output,
                        "홍길동"
                );

        generator.generate(order);

        assertTrue(Files.isDirectory(output));
    }
}